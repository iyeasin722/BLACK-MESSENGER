import crypto from 'node:crypto';
import { NextFunction, Request, Response, Router } from 'express';
import { z } from 'zod';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { validateBody, validateParams, validateQuery } from '../../middleware/validate.middleware';
import { RedisStore } from '../../redis/redis.client';
import { AppError } from '../../utils/appError';
import { ConversationsService } from '../conversations/conversations.routes';

const messageIdParamSchema = z.object({ id: z.string().uuid() });
const conversationIdParamSchema = z.object({ id: z.string().uuid() });

const attachmentSchema = z.object({
  mediaId: z.string().uuid(),
  attachmentType: z.enum(['image', 'video', 'audio', 'file']),
  fileName: z.string().trim().min(1).max(255),
  mimeType: z.string().trim().min(3).max(128),
  sizeBytes: z.number().int().min(0),
  width: z.number().int().positive().optional(),
  height: z.number().int().positive().optional(),
  durationMs: z.number().int().nonnegative().optional(),
});

export const sendMessageSchema = z.object({
  conversationId: z.string().uuid(),
  clientMessageId: z.string().trim().min(1).max(128).default(() => crypto.randomUUID()),
  messageType: z.enum(['text', 'image', 'video', 'audio', 'file', 'system']).default('text'),
  body: z.string().max(16000).default(''),
  replyToMessageId: z.string().uuid().optional(),
  forwardedFromMessageId: z.string().uuid().optional(),
  attachments: z.array(attachmentSchema).max(10).default([]),
  metadata: z.record(z.string(), z.unknown()).default({}),
});

export const editMessageSchema = z.object({
  body: z.string().min(1).max(16000),
});

export const reactionSchema = z.object({
  emoji: z.string().trim().min(1).max(32),
});

const listMessagesQuerySchema = z.object({
  limit: z.coerce.number().int().min(1).max(100).default(40),
  offset: z.coerce.number().int().min(0).default(0),
  q: z.string().trim().max(120).optional(),
  since: z.string().datetime().optional(),
});

export interface MessageDto {
  id: string;
  conversation_id: string;
  sender_id: string;
  client_message_id: string;
  message_type: string;
  body: string;
  reply_to_message_id: string | null;
  forwarded_from_message_id: string | null;
  metadata: Record<string, unknown>;
  edited_at: string | null;
  deleted_at: string | null;
  created_at: string;
  updated_at: string;
  attachments?: unknown[];
  reactions?: unknown[];
}

export const REALTIME_OUTBOX_CHANNEL = 'black:realtime:events';

export class MessagesService {
  constructor(
    private readonly db: Database,
    private readonly redis: RedisStore,
    private readonly conversationsService: ConversationsService,
  ) {}

  async sendMessage(userId: string, input: z.infer<typeof sendMessageSchema>) {
    if (!input.body.trim() && input.attachments.length === 0 && !input.forwardedFromMessageId) {
      throw AppError.badRequest('Message must contain text, attachments, or forwarded source');
    }

    const membership = await this.conversationsService.assertMembership(input.conversationId, userId);

    const convInfo = await this.db.query<{ type: string }>(
      'SELECT type FROM conversations WHERE id = $1',
      [input.conversationId],
    );
    const convType = convInfo.rows[0]?.type;
    if (!convType) {
      throw AppError.notFound('Conversation not found');
    }

    // Channel broadcast authorization: only owner/admin can post to channels
    if (convType === 'channel' && membership.role !== 'owner' && membership.role !== 'admin') {
      throw AppError.forbidden('Only channel owners or admins can publish channel posts', 'CHANNEL_READ_ONLY');
    }

    // Group send permission check
    if (convType === 'group') {
      const gm = await this.db.query<{ can_send_messages: boolean }>(
        `SELECT gm.can_send_messages
         FROM group_members gm
         INNER JOIN groups g ON g.id = gm.group_id
         WHERE g.conversation_id = $1 AND gm.user_id = $2`,
        [input.conversationId, userId],
      );
      if (gm.rows[0] && !gm.rows[0].can_send_messages) {
        throw AppError.forbidden('Messaging is restricted for your role in this group');
      }
    }

    // Private chat block check
    if (convType === 'private') {
      const blockedRes = await this.db.query<{ id: string }>(
        `SELECT b.id FROM blocked_users b
         INNER JOIN conversation_members cm ON cm.conversation_id = $1
         WHERE cm.user_id <> $2
           AND ((b.blocker_id = cm.user_id AND b.blocked_id = $2)
             OR (b.blocker_id = $2 AND b.blocked_id = cm.user_id))
         LIMIT 1`,
        [input.conversationId, userId],
      );
      if (blockedRes.rows.length > 0) {
        throw AppError.forbidden('Cannot send messages when blocked', 'USER_BLOCKED');
      }
    }

    const result = await this.db.withTransaction(async (tx) => {
      // Idempotency / duplicate prevention on (conversation_id, sender_id, client_message_id)
      const duplicate = await tx.query<MessageDto>(
        `SELECT id, conversation_id, sender_id, client_message_id, message_type, body,
                reply_to_message_id, forwarded_from_message_id, metadata, edited_at, deleted_at,
                created_at, updated_at
         FROM messages
         WHERE conversation_id = $1 AND sender_id = $2 AND client_message_id = $3
         LIMIT 1`,
        [input.conversationId, userId, input.clientMessageId],
      );

      if (duplicate.rows[0]) {
        return { message: duplicate.rows[0], deduplicated: true };
      }

      const messageId = crypto.randomUUID();
      const inserted = await tx.query<MessageDto>(
        `INSERT INTO messages (
           id, conversation_id, sender_id, client_message_id, message_type, body,
           reply_to_message_id, forwarded_from_message_id, metadata
         ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9::jsonb)
         RETURNING id, conversation_id, sender_id, client_message_id, message_type, body,
                   reply_to_message_id, forwarded_from_message_id, metadata, edited_at, deleted_at,
                   created_at, updated_at`,
        [
          messageId,
          input.conversationId,
          userId,
          input.clientMessageId,
          input.messageType,
          input.body,
          input.replyToMessageId ?? null,
          input.forwardedFromMessageId ?? null,
          JSON.stringify(input.metadata),
        ],
      );
      const message = inserted.rows[0]!;

      const attachments: unknown[] = [];
      for (const att of input.attachments) {
        const attRes = await tx.query(
          `INSERT INTO message_attachments (
             id, message_id, media_id, attachment_type, file_name, mime_type, size_bytes, width, height, duration_ms
           ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10)
           RETURNING *`,
          [
            crypto.randomUUID(),
            messageId,
            att.mediaId,
            att.attachmentType,
            att.fileName,
            att.mimeType,
            att.sizeBytes,
            att.width ?? null,
            att.height ?? null,
            att.durationMs ?? null,
          ],
        );
        if (attRes.rows[0]) attachments.push(attRes.rows[0]);
      }

      await tx.query(
        'UPDATE conversations SET last_message_id = $2, last_message_at = NOW(), updated_at = NOW() WHERE id = $1',
        [input.conversationId, messageId],
      );

      await tx.query(
        `UPDATE conversation_members
         SET unread_count = unread_count + 1, updated_at = NOW()
         WHERE conversation_id = $1 AND user_id <> $2`,
        [input.conversationId, userId],
      );

      const eventPayload = {
        event: 'message.new',
        conversationId: input.conversationId,
        data: { ...message, attachments },
      };

      await tx.query(
        `INSERT INTO outbox_events (id, aggregate_type, aggregate_id, event_type, payload)
         VALUES ($1, 'message', $2, 'message.new', $3::jsonb)`,
        [crypto.randomUUID(), messageId, JSON.stringify(eventPayload)],
      );

      return { message: { ...message, attachments }, deduplicated: false };
    });

    if (!result.deduplicated) {
      await this.redis.publish(
        REALTIME_OUTBOX_CHANNEL,
        JSON.stringify({
          event: 'message.new',
          conversationId: input.conversationId,
          data: result.message,
        }),
      );
    }

    return result;
  }

  async listMessages(
    userId: string,
    conversationId: string,
    query: z.infer<typeof listMessagesQuerySchema>,
  ) {
    await this.conversationsService.assertMembership(conversationId, userId);

    const conditions: string[] = ['m.conversation_id = $1', 'm.deleted_at IS NULL'];
    const params: unknown[] = [conversationId];

    if (query.q) {
      params.push(`%${query.q}%`);
      conditions.push(`m.body ILIKE $${params.length}`);
    }
    if (query.since) {
      params.push(query.since);
      conditions.push(`m.updated_at >= $${params.length}`);
    }

    params.push(query.limit);
    const limitIdx = params.length;
    params.push(query.offset);
    const offsetIdx = params.length;

    const msgRes = await this.db.query<MessageDto>(
      `SELECT m.id, m.conversation_id, m.sender_id, m.client_message_id, m.message_type, m.body,
              m.reply_to_message_id, m.forwarded_from_message_id, m.metadata, m.edited_at, m.deleted_at,
              m.created_at, m.updated_at
       FROM messages m
       WHERE ${conditions.join(' AND ')}
       ORDER BY m.created_at DESC
       LIMIT $${limitIdx} OFFSET $${offsetIdx}`,
      params,
    );

    const messages = msgRes.rows;
    if (messages.length === 0) return [];

    const ids = messages.map((m) => m.id);
    const inPlaceholders = ids.map((_, idx) => `$${idx + 1}`).join(', ');
    const attRes = await this.db.query<{ message_id: string } & Record<string, unknown>>(
      `SELECT * FROM message_attachments WHERE message_id IN (${inPlaceholders})`,
      ids,
    );
    const reactRes = await this.db.query<{ message_id: string } & Record<string, unknown>>(
      `SELECT * FROM message_reactions WHERE message_id IN (${inPlaceholders})`,
      ids,
    );

    const attMap = new Map<string, unknown[]>();
    for (const row of attRes.rows) {
      const arr = attMap.get(row.message_id) ?? [];
      arr.push(row);
      attMap.set(row.message_id, arr);
    }

    const reactMap = new Map<string, unknown[]>();
    for (const row of reactRes.rows) {
      const arr = reactMap.get(row.message_id) ?? [];
      arr.push(row);
      reactMap.set(row.message_id, arr);
    }

    return messages.map((m) => ({
      ...m,
      attachments: attMap.get(m.id) ?? [],
      reactions: reactMap.get(m.id) ?? [],
    }));
  }

  async editMessage(userId: string, messageId: string, body: string) {
    const updated = await this.db.withTransaction(async (tx) => {
      const existing = await tx.query<MessageDto>(
        'SELECT * FROM messages WHERE id = $1 AND deleted_at IS NULL LIMIT 1',
        [messageId],
      );
      const msg = existing.rows[0];
      if (!msg) {
        throw AppError.notFound('Message not found');
      }
      if (msg.sender_id !== userId) {
        throw AppError.forbidden('You can only edit your own messages');
      }

      const res = await tx.query<MessageDto>(
        `UPDATE messages
         SET body = $2, edited_at = NOW(), updated_at = NOW()
         WHERE id = $1
         RETURNING *`,
        [messageId, body],
      );
      const saved = res.rows[0]!;

      await tx.query(
        `INSERT INTO outbox_events (id, aggregate_type, aggregate_id, event_type, payload)
         VALUES ($1, 'message', $2, 'message.updated', $3::jsonb)`,
        [
          crypto.randomUUID(),
          messageId,
          JSON.stringify({
            event: 'message.updated',
            conversationId: msg.conversation_id,
            data: saved,
          }),
        ],
      );

      return saved;
    });

    await this.redis.publish(
      REALTIME_OUTBOX_CHANNEL,
      JSON.stringify({
        event: 'message.updated',
        conversationId: updated.conversation_id,
        data: updated,
      }),
    );

    return updated;
  }

  async deleteMessage(userId: string, messageId: string): Promise<{ deleted: true; conversationId: string }> {
    const out = await this.db.withTransaction(async (tx) => {
      const existing = await tx.query<MessageDto>(
        'SELECT * FROM messages WHERE id = $1 AND deleted_at IS NULL LIMIT 1',
        [messageId],
      );
      const msg = existing.rows[0];
      if (!msg) {
        throw AppError.notFound('Message not found');
      }

      const member = await this.conversationsService.assertMembership(msg.conversation_id, userId);
      if (msg.sender_id !== userId && member.role !== 'owner' && member.role !== 'admin') {
        throw AppError.forbidden('Insufficient permission to delete this message');
      }

      await tx.query(
        `UPDATE messages
         SET deleted_at = NOW(), body = '', updated_at = NOW()
         WHERE id = $1`,
        [messageId],
      );

      await tx.query(
        `INSERT INTO outbox_events (id, aggregate_type, aggregate_id, event_type, payload)
         VALUES ($1, 'message', $2, 'message.deleted', $3::jsonb)`,
        [
          crypto.randomUUID(),
          messageId,
          JSON.stringify({
            event: 'message.deleted',
            conversationId: msg.conversation_id,
            data: { messageId, conversationId: msg.conversation_id, deletedBy: userId },
          }),
        ],
      );

      return { deleted: true as const, conversationId: msg.conversation_id };
    });

    await this.redis.publish(
      REALTIME_OUTBOX_CHANNEL,
      JSON.stringify({
        event: 'message.deleted',
        conversationId: out.conversationId,
        data: { messageId, conversationId: out.conversationId, deletedBy: userId },
      }),
    );

    return out;
  }

  async toggleReaction(userId: string, messageId: string, emoji: string) {
    const msgRes = await this.db.query<{ conversation_id: string }>(
      'SELECT conversation_id FROM messages WHERE id = $1 AND deleted_at IS NULL',
      [messageId],
    );
    const msg = msgRes.rows[0];
    if (!msg) {
      throw AppError.notFound('Message not found');
    }
    await this.conversationsService.assertMembership(msg.conversation_id, userId);

    const existing = await this.db.query<{ id: string }>(
      'SELECT id FROM message_reactions WHERE message_id = $1 AND user_id = $2 AND emoji = $3',
      [messageId, userId, emoji],
    );

    let action: 'added' | 'removed';
    if (existing.rows[0]) {
      await this.db.query('DELETE FROM message_reactions WHERE id = $1', [existing.rows[0].id]);
      action = 'removed';
    } else {
      await this.db.query(
        'INSERT INTO message_reactions (id, message_id, user_id, emoji) VALUES ($1, $2, $3, $4)',
        [crypto.randomUUID(), messageId, userId, emoji],
      );
      action = 'added';
    }

    await this.redis.publish(
      REALTIME_OUTBOX_CHANNEL,
      JSON.stringify({
        event: 'message.updated',
        conversationId: msg.conversation_id,
        data: { messageId, conversationId: msg.conversation_id, reaction: { userId, emoji, action } },
      }),
    );

    return { messageId, emoji, action };
  }

  async markRead(userId: string, messageId: string) {
    const msgRes = await this.db.query<{ conversation_id: string }>(
      'SELECT conversation_id FROM messages WHERE id = $1 AND deleted_at IS NULL',
      [messageId],
    );
    const msg = msgRes.rows[0];
    if (!msg) {
      throw AppError.notFound('Message not found');
    }
    await this.conversationsService.assertMembership(msg.conversation_id, userId);

    const readAt = new Date().toISOString();
    await this.db.withTransaction(async (tx) => {
      await tx.query(
        `INSERT INTO message_receipts (id, message_id, user_id, delivered_at, read_at)
         VALUES ($1, $2, $3, NOW(), NOW())
         ON CONFLICT (message_id, user_id)
         DO UPDATE SET delivered_at = COALESCE(message_receipts.delivered_at, NOW()),
                       read_at = NOW(),
                       updated_at = NOW()`,
        [crypto.randomUUID(), messageId, userId],
      );
      await tx.query(
        `UPDATE conversation_members
         SET last_read_message_id = $3, last_read_at = NOW(), unread_count = 0, updated_at = NOW()
         WHERE conversation_id = $1 AND user_id = $2`,
        [msg.conversation_id, userId, messageId],
      );
    });

    const payload = {
      event: 'message.read',
      conversationId: msg.conversation_id,
      data: { messageId, conversationId: msg.conversation_id, userId, readAt },
    };
    await this.redis.publish(REALTIME_OUTBOX_CHANNEL, JSON.stringify(payload));
    return { messageId, conversationId: msg.conversation_id, readAt };
  }

  async markDelivered(userId: string, messageId: string) {
    const msgRes = await this.db.query<{ conversation_id: string }>(
      'SELECT conversation_id FROM messages WHERE id = $1 AND deleted_at IS NULL',
      [messageId],
    );
    const msg = msgRes.rows[0];
    if (!msg) {
      throw AppError.notFound('Message not found');
    }
    await this.conversationsService.assertMembership(msg.conversation_id, userId);

    const deliveredAt = new Date().toISOString();
    await this.db.query(
      `INSERT INTO message_receipts (id, message_id, user_id, delivered_at)
       VALUES ($1, $2, $3, NOW())
       ON CONFLICT (message_id, user_id)
       DO UPDATE SET delivered_at = COALESCE(message_receipts.delivered_at, NOW()), updated_at = NOW()`,
      [crypto.randomUUID(), messageId, userId],
    );

    await this.redis.publish(
      REALTIME_OUTBOX_CHANNEL,
      JSON.stringify({
        event: 'message.delivered',
        conversationId: msg.conversation_id,
        data: { messageId, conversationId: msg.conversation_id, userId, deliveredAt },
      }),
    );
    return { messageId, conversationId: msg.conversation_id, deliveredAt };
  }
}

export function createMessagesRouter(
  messagesService: MessagesService,
  config: AppConfig,
  db: Database,
): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);

  router.use(requireAuth);

  router.post(
    '/',
    validateBody(sendMessageSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await messagesService.sendMessage(req.auth!.userId, req.body);
        res.status(result.deduplicated ? 200 : 201).json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.patch(
    '/:id',
    validateParams(messageIdParamSchema),
    validateBody(editMessageSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const message = await messagesService.editMessage(
          req.auth!.userId,
          req.params.id!,
          req.body.body,
        );
        res.json({ success: true, data: { message } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.delete(
    '/:id',
    validateParams(messageIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await messagesService.deleteMessage(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/:id/reactions',
    validateParams(messageIdParamSchema),
    validateBody(reactionSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await messagesService.toggleReaction(
          req.auth!.userId,
          req.params.id!,
          req.body.emoji,
        );
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/:id/read',
    validateParams(messageIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await messagesService.markRead(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/:id/delivered',
    validateParams(messageIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await messagesService.markDelivered(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  return router;
}

export function attachConversationMessagesRoute(
  conversationsRouter: Router,
  messagesService: MessagesService,
): void {
  conversationsRouter.get(
    '/:id/messages',
    validateParams(conversationIdParamSchema),
    validateQuery(listMessagesQuerySchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const query = req.query as unknown as z.infer<typeof listMessagesQuerySchema>;
        const messages = await messagesService.listMessages(
          req.auth!.userId,
          req.params.id!,
          query,
        );
        res.json({ success: true, data: { messages } });
      } catch (err) {
        next(err);
      }
    },
  );
}
