import crypto from 'node:crypto';
import http from 'node:http';
import { Logger } from 'pino';
import { Server as SocketIoServer, Socket } from 'socket.io';
import { z } from 'zod';
import { AppConfig } from '../config/env';
import { Database } from '../database/pool';
import { ConversationsService } from '../modules/conversations/conversations.routes';
import { MessagesService, REALTIME_OUTBOX_CHANNEL } from '../modules/messages/messages.routes';
import { RedisStore } from '../redis/redis.client';
import { AppError } from '../utils/appError';
import { verifyAccessToken } from '../utils/crypto';
import { PubSubRealtimeEvent } from './ws.types';

const conversationRoomSchema = z.object({
  conversationId: z.string().uuid(),
});

const sendMessageEventSchema = z.object({
  conversationId: z.string().uuid(),
  clientMessageId: z.string().trim().min(1).max(128).optional(),
  messageType: z.enum(['text', 'image', 'video', 'audio', 'file', 'system']).default('text'),
  body: z.string().max(16000).default(''),
  replyToMessageId: z.string().uuid().optional(),
  forwardedFromMessageId: z.string().uuid().optional(),
  metadata: z.record(z.string(), z.unknown()).default({}),
});

const editMessageEventSchema = z.object({
  messageId: z.string().uuid(),
  body: z.string().min(1).max(16000),
});

const messageIdEventSchema = z.object({
  messageId: z.string().uuid(),
});

const reactEventSchema = z.object({
  messageId: z.string().uuid(),
  emoji: z.string().trim().min(1).max(32),
});

const callSignalEventSchema = z.object({
  conversationId: z.string().uuid(),
  signalType: z.enum(['offer', 'answer', 'ice', 'hangup', 'ringing']),
  callId: z.string().min(1).max(128),
  data: z.record(z.string(), z.unknown()).default({}),
});

interface SocketAuthData {
  userId: string;
  sessionId: string;
  deviceId: string;
}

type AckCallback = (response: { ok: boolean; data?: unknown; error?: { code: string; message: string } }) => void;

const userRoom = (userId: string): string => `user:${userId}`;
const conversationRoom = (conversationId: string): string => `conv:${conversationId}`;

/**
 * Socket.io real-time gateway complementing the raw `/ws` WebSocket gateway.
 * Reuses the exact same JWT + PostgreSQL active-session authentication,
 * conversation membership enforcement, CORS allowlist, and Redis Pub/Sub fanout.
 */
export class SocketIoGateway {
  private io: SocketIoServer | null = null;

  constructor(
    private readonly config: AppConfig,
    private readonly db: Database,
    private readonly redis: RedisStore,
    private readonly conversationsService: ConversationsService,
    private readonly messagesService: MessagesService,
    private readonly logger: Logger,
  ) {}

  async attach(server: http.Server): Promise<void> {
    this.io = new SocketIoServer(server, {
      path: '/socket.io',
      cors: {
        origin: this.config.corsOrigins,
        credentials: true,
        methods: ['GET', 'POST'],
      },
      maxHttpBufferSize: 1 * 1024 * 1024,
    });

    this.io.use((socket, next) => {
      this.authenticateSocket(socket)
        .then(() => next())
        .catch((err) => {
          this.logger.warn({ err }, 'Socket.io authentication rejected');
          next(new Error('UNAUTHORIZED'));
        });
    });

    await this.redis.subscribe(REALTIME_OUTBOX_CHANNEL, async (_channel, raw) => {
      try {
        const parsed = JSON.parse(raw) as PubSubRealtimeEvent;
        await this.fanoutPubSubEvent(parsed);
      } catch (err) {
        this.logger.error({ err }, 'Failed to process Socket.io Pub/Sub event');
      }
    });

    this.io.on('connection', (socket) => {
      const auth = socket.data as SocketAuthData;
      void socket.join(userRoom(auth.userId));

      socket.emit('connection:ready', {
        userId: auth.userId,
        sessionId: auth.sessionId,
        deviceId: auth.deviceId,
        timestamp: new Date().toISOString(),
      });

      this.registerHandlers(socket, auth);
    });
  }

  async close(): Promise<void> {
    if (!this.io) return;
    await new Promise<void>((resolve) => {
      this.io!.close(() => resolve());
    });
    this.io = null;
  }

  private extractToken(socket: Socket): string | null {
    const authToken = socket.handshake.auth?.token;
    if (typeof authToken === 'string' && authToken.trim().length > 0) {
      return authToken.replace(/^Bearer\s+/i, '').trim();
    }
    const header = socket.handshake.headers.authorization;
    if (typeof header === 'string' && header.startsWith('Bearer ')) {
      return header.slice('Bearer '.length).trim();
    }
    return null;
  }

  private async authenticateSocket(socket: Socket): Promise<void> {
    const token = this.extractToken(socket);
    if (!token) {
      throw AppError.unauthorized('Missing Socket.io access token');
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

    socket.data = {
      userId: payload.sub,
      sessionId: payload.sid,
      deviceId: payload.did,
    } satisfies SocketAuthData;
  }

  private registerHandlers(socket: Socket, auth: SocketAuthData): void {
    const run = async (ack: AckCallback | undefined, fn: () => Promise<unknown>) => {
      try {
        const data = await fn();
        if (typeof ack === 'function') ack({ ok: true, data });
      } catch (err) {
        const code = err instanceof AppError ? err.code : 'SOCKET_ERROR';
        const message = err instanceof AppError ? err.message : 'Request failed';
        if (typeof ack === 'function') ack({ ok: false, error: { code, message } });
      }
    };

    socket.on('conversation:join', (payload: unknown, ack?: AckCallback) => {
      void run(ack, async () => {
        const { conversationId } = conversationRoomSchema.parse(payload);
        await this.conversationsService.assertMembership(conversationId, auth.userId);
        await socket.join(conversationRoom(conversationId));
        return { conversationId, joined: true };
      });
    });

    socket.on('conversation:leave', (payload: unknown, ack?: AckCallback) => {
      void run(ack, async () => {
        const { conversationId } = conversationRoomSchema.parse(payload);
        await socket.leave(conversationRoom(conversationId));
        return { conversationId, joined: false };
      });
    });

    socket.on('message:send', (payload: unknown, ack?: AckCallback) => {
      void run(ack, async () => {
        const input = sendMessageEventSchema.parse(payload);
        const result = await this.messagesService.sendMessage(auth.userId, {
          ...input,
          clientMessageId: input.clientMessageId || crypto.randomUUID(),
          attachments: [],
        });
        return { message: result.message, deduplicated: result.deduplicated };
      });
    });

    socket.on('message:edit', (payload: unknown, ack?: AckCallback) => {
      void run(ack, async () => {
        const { messageId, body } = editMessageEventSchema.parse(payload);
        return this.messagesService.editMessage(auth.userId, messageId, body);
      });
    });

    socket.on('message:delete', (payload: unknown, ack?: AckCallback) => {
      void run(ack, async () => {
        const { messageId } = messageIdEventSchema.parse(payload);
        return this.messagesService.deleteMessage(auth.userId, messageId);
      });
    });

    socket.on('message:react', (payload: unknown, ack?: AckCallback) => {
      void run(ack, async () => {
        const { messageId, emoji } = reactEventSchema.parse(payload);
        return this.messagesService.toggleReaction(auth.userId, messageId, emoji);
      });
    });

    socket.on('message:read', (payload: unknown, ack?: AckCallback) => {
      void run(ack, async () => {
        const { messageId } = messageIdEventSchema.parse(payload);
        return this.messagesService.markRead(auth.userId, messageId);
      });
    });

    for (const event of ['typing:start', 'typing:stop'] as const) {
      socket.on(event, (payload: unknown, ack?: AckCallback) => {
        void run(ack, async () => {
          const { conversationId } = conversationRoomSchema.parse(payload);
          await this.conversationsService.assertMembership(conversationId, auth.userId);
          socket.to(conversationRoom(conversationId)).emit(event, {
            conversationId,
            userId: auth.userId,
            timestamp: new Date().toISOString(),
          });
          return { ok: true };
        });
      });
    }

    socket.on('call:signal', (payload: unknown, ack?: AckCallback) => {
      void run(ack, async () => {
        const input = callSignalEventSchema.parse(payload);
        await this.conversationsService.assertMembership(input.conversationId, auth.userId);
        await this.redis.publish(
          REALTIME_OUTBOX_CHANNEL,
          JSON.stringify({
            event: 'call.signal',
            conversationId: input.conversationId,
            data: {
              ...input,
              fromUserId: auth.userId,
            },
          } satisfies PubSubRealtimeEvent),
        );
        return { relayed: true };
      });
    });
  }

  private async fanoutPubSubEvent(evt: PubSubRealtimeEvent): Promise<void> {
    if (!this.io) return;
    const envelope = {
      type: evt.event,
      data: evt.data,
      timestamp: new Date().toISOString(),
    };

    if (evt.targetUserIds && evt.targetUserIds.length > 0) {
      for (const uid of evt.targetUserIds) {
        this.io.to(userRoom(uid)).emit(evt.event, envelope);
      }
      return;
    }

    if (evt.conversationId) {
      const memberIds = await this.conversationsService.getConversationMemberIds(evt.conversationId);
      for (const uid of memberIds) {
        this.io.to(userRoom(uid)).emit(evt.event, envelope);
      }
    }
  }
}
