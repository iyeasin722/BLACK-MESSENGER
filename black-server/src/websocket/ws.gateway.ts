import crypto from 'node:crypto';
import http from 'node:http';
import { Logger } from 'pino';
import { WebSocket, WebSocketServer } from 'ws';
import { AppConfig } from '../config/env';
import { Database } from '../database/pool';
import { ConversationsService } from '../modules/conversations/conversations.routes';
import { MessagesService, REALTIME_OUTBOX_CHANNEL } from '../modules/messages/messages.routes';
import { RedisStore } from '../redis/redis.client';
import { AppError } from '../utils/appError';
import { verifyAccessToken } from '../utils/crypto';
import { PubSubRealtimeEvent, WsClientEnvelope, wsClientEnvelopeSchema, WsServerFrame } from './ws.types';

interface AuthedSocket extends WebSocket {
  userId: string;
  sessionId: string;
  deviceId: string;
  isAlive: boolean;
}

export class WebSocketGateway {
  private wss: WebSocketServer | null = null;
  private httpServer: http.Server | null = null;
  private upgradeHandler: ((req: http.IncomingMessage, socket: import('node:stream').Duplex, head: Buffer) => void) | null = null;
  private heartbeatTimer: NodeJS.Timeout | null = null;
  private readonly userSockets = new Map<string, Set<AuthedSocket>>();

  constructor(
    private readonly config: AppConfig,
    private readonly db: Database,
    private readonly redis: RedisStore,
    private readonly conversationsService: ConversationsService,
    private readonly messagesService: MessagesService,
    private readonly logger: Logger,
  ) {}

  async attach(server: http.Server): Promise<void> {
    this.httpServer = server;
    this.wss = new WebSocketServer({ noServer: true });
    this.upgradeHandler = (req, socket, head) => {
      const url = new URL(req.url || '/', 'http://localhost');
      if (url.pathname !== '/ws' || !this.wss) {
        return;
      }
      this.wss.handleUpgrade(req, socket, head, (ws) => {
        this.wss?.emit('connection', ws, req);
      });
    };
    server.on('upgrade', this.upgradeHandler);

    await this.redis.subscribe(REALTIME_OUTBOX_CHANNEL, async (_channel, raw) => {
      try {
        const parsed = JSON.parse(raw) as PubSubRealtimeEvent;
        await this.fanoutPubSubEvent(parsed);
      } catch (err) {
        this.logger.error({ err }, 'Failed to process WebSocket Pub/Sub message');
      }
    });

    this.wss.on('connection', (socket, req) => {
      this.handleConnection(socket as AuthedSocket, req).catch((err) => {
        this.logger.warn({ err }, 'WebSocket authentication rejected');
        this.sendFrame(socket, {
          type: 'error',
          data: { code: 'UNAUTHORIZED', message: 'Authentication required' },
          timestamp: new Date().toISOString(),
        });
        socket.close(4001, 'Unauthorized');
      });
    });

    this.heartbeatTimer = setInterval(() => {
      if (!this.wss) return;
      for (const client of this.wss.clients) {
        const authed = client as AuthedSocket;
        if (!authed.isAlive) {
          authed.terminate();
          continue;
        }
        authed.isAlive = false;
        authed.ping();
      }
    }, this.config.wsHeartbeatIntervalMs);
  }

  async close(): Promise<void> {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer);
      this.heartbeatTimer = null;
    }
    if (this.httpServer && this.upgradeHandler) {
      this.httpServer.off('upgrade', this.upgradeHandler);
      this.upgradeHandler = null;
      this.httpServer = null;
    }
    if (this.wss) {
      for (const client of this.wss.clients) {
        client.close(1001, 'Server shutting down');
      }
      await new Promise<void>((resolve) => {
        this.wss!.close(() => resolve());
      });
      this.wss = null;
    }
    this.userSockets.clear();
  }

  private extractToken(req: http.IncomingMessage): string | null {
    const authHeader = req.headers.authorization;
    if (typeof authHeader === 'string' && authHeader.startsWith('Bearer ')) {
      return authHeader.slice('Bearer '.length).trim();
    }
    const url = new URL(req.url || '/ws', 'http://localhost');
    const queryToken = url.searchParams.get('token');
    if (queryToken) return queryToken.trim();

    const protocolHeader = req.headers['sec-websocket-protocol'];
    if (typeof protocolHeader === 'string' && protocolHeader.startsWith('bearer,')) {
      return protocolHeader.slice('bearer,'.length).trim();
    }
    return null;
  }

  private async handleConnection(socket: AuthedSocket, req: http.IncomingMessage): Promise<void> {
    const token = this.extractToken(req);
    if (!token) {
      throw AppError.unauthorized('Missing WebSocket token');
    }

    const payload = verifyAccessToken(token, this.config);
    const sessionRes = await this.db.query<{
      id: string;
      revoked_at: string | null;
      expires_at: string;
      account_status: string;
    }>(
      `SELECT s.id, s.revoked_at, s.expires_at, u.account_status
       FROM user_sessions s
       INNER JOIN users u ON u.id = s.user_id
       WHERE s.id = $1 AND s.user_id = $2`,
      [payload.sid, payload.sub],
    );
    const session = sessionRes.rows[0];
    if (
      !session ||
      session.revoked_at !== null ||
      session.account_status !== 'active' ||
      new Date(session.expires_at).getTime() <= Date.now()
    ) {
      throw AppError.unauthorized('Session inactive or expired');
    }

    socket.userId = payload.sub;
    socket.sessionId = payload.sid;
    socket.deviceId = payload.did;
    socket.isAlive = true;

    let set = this.userSockets.get(socket.userId);
    if (!set) {
      set = new Set();
      this.userSockets.set(socket.userId, set);
    }
    set.add(socket);

    await this.markPresence(socket.userId, 'online');

    socket.on('pong', () => {
      socket.isAlive = true;
    });

    socket.on('message', (raw) => {
      this.handleMessage(socket, raw.toString('utf8')).catch((err) => {
        const message = err instanceof AppError ? err.message : 'Failed to process WebSocket frame';
        const code = err instanceof AppError ? err.code : 'WS_ERROR';
        this.sendFrame(socket, {
          type: 'error',
          data: { code, message },
          timestamp: new Date().toISOString(),
        });
      });
    });

    socket.on('close', () => {
      const currentSet = this.userSockets.get(socket.userId);
      if (currentSet) {
        currentSet.delete(socket);
        if (currentSet.size === 0) {
          this.userSockets.delete(socket.userId);
          this.markPresence(socket.userId, 'offline').catch(() => undefined);
        }
      }
    });

    this.sendFrame(socket, {
      type: 'connection.ready',
      data: {
        userId: socket.userId,
        sessionId: socket.sessionId,
        deviceId: socket.deviceId,
        heartbeatIntervalMs: this.config.wsHeartbeatIntervalMs,
      },
      timestamp: new Date().toISOString(),
    });
  }

  private async markPresence(userId: string, status: 'online' | 'offline'): Promise<void> {
    if (status === 'online') {
      await this.redis.sadd('presence:online', userId);
    } else {
      await this.redis.srem('presence:online', userId);
      await this.db.query('UPDATE users SET last_seen_at = NOW(), updated_at = NOW() WHERE id = $1', [userId]);
    }

    const peerRes = await this.db.query<{ user_id: string }>(
      `SELECT DISTINCT cm2.user_id
       FROM conversation_members cm1
       INNER JOIN conversation_members cm2 ON cm2.conversation_id = cm1.conversation_id
       WHERE cm1.user_id = $1 AND cm2.user_id <> $1`,
      [userId],
    );
    const targetUserIds = peerRes.rows.map((r) => r.user_id);
    if (targetUserIds.length > 0) {
      await this.redis.publish(
        REALTIME_OUTBOX_CHANNEL,
        JSON.stringify({
          event: 'user.status',
          targetUserIds,
          data: { userId, status, lastSeenAt: status === 'offline' ? new Date().toISOString() : null },
        } satisfies PubSubRealtimeEvent),
      );
    }
  }

  private async handleMessage(socket: AuthedSocket, rawText: string): Promise<void> {
    let parsedJson: unknown;
    try {
      parsedJson = JSON.parse(rawText);
    } catch {
      throw AppError.badRequest('Malformed JSON WebSocket frame', undefined, 'INVALID_JSON');
    }

    const envelope: WsClientEnvelope = wsClientEnvelopeSchema.parse(parsedJson);
    const ackId = envelope.ackId;

    switch (envelope.type) {
      case 'ping': {
        this.sendFrame(socket, {
          type: 'pong',
          ackId,
          data: { ts: Date.now() },
          timestamp: new Date().toISOString(),
        });
        return;
      }

      case 'user.online': {
        await this.markPresence(socket.userId, 'online');
        this.sendAck(socket, ackId, { status: 'online' });
        return;
      }

      case 'user.offline': {
        await this.markPresence(socket.userId, 'offline');
        this.sendAck(socket, ackId, { status: 'offline' });
        return;
      }

      case 'typing.start':
      case 'typing.stop': {
        await this.conversationsService.assertMembership(envelope.payload.conversationId, socket.userId);
        await this.redis.publish(
          REALTIME_OUTBOX_CHANNEL,
          JSON.stringify({
            event: envelope.type,
            conversationId: envelope.payload.conversationId,
            data: {
              conversationId: envelope.payload.conversationId,
              userId: socket.userId,
            },
          } satisfies PubSubRealtimeEvent),
        );
        this.sendAck(socket, ackId, { ok: true });
        return;
      }

      case 'message.send': {
        const result = await this.messagesService.sendMessage(socket.userId, {
          ...envelope.payload,
          clientMessageId: envelope.payload.clientMessageId || crypto.randomUUID(),
          attachments: [],
        });
        this.sendAck(socket, ackId, {
          messageId: result.message.id,
          deduplicated: result.deduplicated,
        });
        return;
      }

      case 'message.edit': {
        const updated = await this.messagesService.editMessage(
          socket.userId,
          envelope.payload.messageId,
          envelope.payload.body,
        );
        this.sendAck(socket, ackId, { messageId: updated.id });
        return;
      }

      case 'message.delete': {
        const deleted = await this.messagesService.deleteMessage(socket.userId, envelope.payload.messageId);
        this.sendAck(socket, ackId, deleted);
        return;
      }

      case 'message.read': {
        const receipt = await this.messagesService.markRead(socket.userId, envelope.payload.messageId);
        this.sendAck(socket, ackId, receipt);
        return;
      }

      case 'call.signal': {
        await this.conversationsService.assertMembership(envelope.payload.conversationId, socket.userId);
        await this.redis.publish(
          REALTIME_OUTBOX_CHANNEL,
          JSON.stringify({
            event: 'call.signal',
            conversationId: envelope.payload.conversationId,
            data: {
              ...envelope.payload,
              fromUserId: socket.userId,
            },
          } satisfies PubSubRealtimeEvent),
        );
        this.sendAck(socket, ackId, { relayed: true });
        return;
      }
    }
  }

  private async fanoutPubSubEvent(event: PubSubRealtimeEvent): Promise<void> {
    let recipients: string[] = [];
    if (event.targetUserIds && event.targetUserIds.length > 0) {
      recipients = event.targetUserIds;
    } else if (event.conversationId) {
      recipients = await this.conversationsService.getConversationMemberIds(event.conversationId);
    }

    const frame: WsServerFrame = {
      type: event.event,
      data: event.data,
      timestamp: new Date().toISOString(),
    };

    for (const userId of recipients) {
      const sockets = this.userSockets.get(userId);
      if (!sockets) continue;
      for (const ws of sockets) {
        this.sendFrame(ws, frame);
      }
    }
  }

  private sendAck(socket: WebSocket, ackId: string | undefined, data: unknown): void {
    if (!ackId) return;
    this.sendFrame(socket, {
      type: 'ack',
      ackId,
      data,
      timestamp: new Date().toISOString(),
    });
  }

  private sendFrame(socket: WebSocket, frame: WsServerFrame): void {
    if (socket.readyState === WebSocket.OPEN) {
      socket.send(JSON.stringify(frame));
    }
  }
}
