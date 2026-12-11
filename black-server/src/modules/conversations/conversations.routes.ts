import crypto from 'node:crypto';
import { NextFunction, Request, Response, Router } from 'express';
import { z } from 'zod';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { validateBody, validateParams, validateQuery } from '../../middleware/validate.middleware';
import { RedisStore } from '../../redis/redis.client';
import { AppError } from '../../utils/appError';

const conversationIdParamSchema = z.object({ id: z.string().uuid() });

const createConversationSchema = z.object({
  type: z.enum(['private', 'saved']),
  targetUserId: z.string().uuid().optional(),
  title: z.string().trim().max(160).optional(),
});

const listConversationsQuerySchema = z.object({
  limit: z.coerce.number().int().min(1).max(100).default(30),
  offset: z.coerce.number().int().min(0).default(0),
});

export class ConversationsService {
  constructor(
    private readonly db: Database,
    private readonly redis: RedisStore,
  ) {}

  async assertMembership(conversationId: string, userId: string): Promise<{ role: string }> {
    const cacheKey = `conv_member:${conversationId}:${userId}`;
    const cached = await this.redis.get(cacheKey);
    if (cached) {
      return { role: cached };
    }

    const res = await this.db.query<{ role: string }>(
      `SELECT role FROM conversation_members
       WHERE conversation_id = $1 AND user_id = $2
       LIMIT 1`,
      [conversationId, userId],
    );
    const row = res.rows[0];
    if (!row) {
      throw AppError.forbidden('You are not a member of this conversation', 'NOT_CONVERSATION_MEMBER');
    }
    await this.redis.set(cacheKey, row.role, 120);
    return row;
  }

  async invalidateMembershipCache(conversationId: string, userId: string): Promise<void> {
    await this.redis.del(`conv_member:${conversationId}:${userId}`);
  }

  async getConversationMemberIds(conversationId: string): Promise<string[]> {
    const res = await this.db.query<{ user_id: string }>(
      'SELECT user_id FROM conversation_members WHERE conversation_id = $1',
      [conversationId],
    );
    return res.rows.map((r) => r.user_id);
  }

  async createConversation(userId: string, input: z.infer<typeof createConversationSchema>) {
    if (input.type === 'saved') {
      const directKey = `saved:${userId}`;
      return this.db.withTransaction(async (tx) => {
        const existing = await tx.query(
          'SELECT id, type, title, created_by, last_message_id, last_message_at, created_at FROM conversations WHERE direct_key = $1',
          [directKey],
        );
        if (existing.rows[0]) {
          return existing.rows[0];
        }
        const convId = crypto.randomUUID();
        const inserted = await tx.query(
          `INSERT INTO conversations (id, type, direct_key, title, created_by)
           VALUES ($1, 'saved', $2, $3, $4)
           RETURNING id, type, title, created_by, last_message_id, last_message_at, created_at`,
          [convId, directKey, input.title || 'Saved Messages', userId],
        );
        await tx.query(
          `INSERT INTO conversation_members (id, conversation_id, user_id, role)
           VALUES ($1, $2, $3, 'owner')`,
          [crypto.randomUUID(), convId, userId],
        );
        return inserted.rows[0];
      });
    }

    if (!input.targetUserId) {
      throw AppError.badRequest('targetUserId is required for private conversations');
    }
    if (input.targetUserId === userId) {
      throw AppError.badRequest('Use type "saved" to create Saved Messages with yourself');
    }

    // Verify target user exists & neither blocked the other
    const targetRes = await this.db.query<{ id: string }>(
      "SELECT id FROM users WHERE id = $1 AND account_status = 'active'",
      [input.targetUserId],
    );
    if (!targetRes.rows[0]) {
      throw AppError.notFound('Target user not found', 'USER_NOT_FOUND');
    }

    const blockRes = await this.db.query<{ id: string }>(
      `SELECT id FROM blocked_users
       WHERE (blocker_id = $1 AND blocked_id = $2)
          OR (blocker_id = $2 AND blocked_id = $1)
       LIMIT 1`,
      [userId, input.targetUserId],
    );
    if (blockRes.rows.length > 0) {
      throw AppError.forbidden('Cannot start conversation with blocked user', 'USER_BLOCKED');
    }

    const [first, second] = [userId, input.targetUserId].sort();
    const directKey = `dm:${first}:${second}`;

    return this.db.withTransaction(async (tx) => {
      const existing = await tx.query(
        'SELECT id, type, title, created_by, last_message_id, last_message_at, created_at FROM conversations WHERE direct_key = $1',
        [directKey],
      );
      if (existing.rows[0]) {
        return existing.rows[0];
      }

      const convId = crypto.randomUUID();
      const inserted = await tx.query(
        `INSERT INTO conversations (id, type, direct_key, title, created_by)
         VALUES ($1, 'private', $2, $3, $4)
         RETURNING id, type, title, created_by, last_message_id, last_message_at, created_at`,
        [convId, directKey, input.title ?? null, userId],
      );

      await tx.query(
        `INSERT INTO conversation_members (id, conversation_id, user_id, role)
         VALUES ($1, $2, $3, 'member'), ($4, $2, $5, 'member')`,
        [crypto.randomUUID(), convId, userId, crypto.randomUUID(), input.targetUserId!],
      );

      return inserted.rows[0];
    });
  }

  async listConversations(userId: string, limit: number, offset: number) {
    const res = await this.db.query(
      `SELECT c.id, c.type, c.title, c.last_message_id, c.last_message_at, c.created_at,
              cm.role AS my_role, cm.is_muted, cm.unread_count, cm.last_read_message_id
       FROM conversations c
       INNER JOIN conversation_members cm ON cm.conversation_id = c.id
       WHERE cm.user_id = $1
       ORDER BY COALESCE(c.last_message_at, c.created_at) DESC
       LIMIT $2 OFFSET $3`,
      [userId, limit, offset],
    );
    return res.rows;
  }

  async getConversation(userId: string, conversationId: string) {
    await this.assertMembership(conversationId, userId);

    const convRes = await this.db.query(
      `SELECT id, type, title, created_by, last_message_id, last_message_at, created_at, updated_at
       FROM conversations
       WHERE id = $1`,
      [conversationId],
    );
    const conversation = convRes.rows[0];
    if (!conversation) {
      throw AppError.notFound('Conversation not found', 'CONVERSATION_NOT_FOUND');
    }

    const membersRes = await this.db.query(
      `SELECT cm.user_id, cm.role, cm.is_muted, cm.last_read_message_id, cm.last_read_at,
              u.username, p.display_name, p.avatar_url
       FROM conversation_members cm
       INNER JOIN users u ON u.id = cm.user_id
       INNER JOIN user_profiles p ON p.user_id = cm.user_id
       WHERE cm.conversation_id = $1`,
      [conversationId],
    );

    return {
      ...conversation,
      members: membersRes.rows,
    };
  }

  async deleteOrLeaveConversation(userId: string, conversationId: string): Promise<{ left: true }> {
    const membership = await this.assertMembership(conversationId, userId);

    await this.db.withTransaction(async (tx) => {
      const convRes = await tx.query<{ type: string; created_by: string }>(
        'SELECT type, created_by FROM conversations WHERE id = $1',
        [conversationId],
      );
      const conv = convRes.rows[0];
      if (!conv) {
        throw AppError.notFound('Conversation not found');
      }

      if (conv.type === 'private' || conv.type === 'saved') {
        await tx.query('DELETE FROM conversation_members WHERE conversation_id = $1 AND user_id = $2', [
          conversationId,
          userId,
        ]);
        const remaining = await tx.query<{ count: string }>(
          'SELECT COUNT(*)::text AS count FROM conversation_members WHERE conversation_id = $1',
          [conversationId],
        );
        if (Number.parseInt(remaining.rows[0]?.count ?? '0', 10) === 0) {
          await tx.query('DELETE FROM conversations WHERE id = $1', [conversationId]);
        }
      } else if (membership.role === 'owner') {
        await tx.query('DELETE FROM conversations WHERE id = $1', [conversationId]);
      } else {
        await tx.query('DELETE FROM conversation_members WHERE conversation_id = $1 AND user_id = $2', [
          conversationId,
          userId,
        ]);
      }
    });

    await this.invalidateMembershipCache(conversationId, userId);
    return { left: true };
  }
}

export function createConversationsRouter(
  conversationsService: ConversationsService,
  config: AppConfig,
  db: Database,
): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);

  router.use(requireAuth);

  router.post(
    '/',
    validateBody(createConversationSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const conversation = await conversationsService.createConversation(req.auth!.userId, req.body);
        res.status(201).json({ success: true, data: { conversation } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.get(
    '/',
    validateQuery(listConversationsQuerySchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const { limit, offset } = req.query as unknown as z.infer<typeof listConversationsQuerySchema>;
        const conversations = await conversationsService.listConversations(req.auth!.userId, limit, offset);
        res.json({ success: true, data: { conversations } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.get(
    '/:id',
    validateParams(conversationIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const conversation = await conversationsService.getConversation(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: { conversation } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.delete(
    '/:id',
    validateParams(conversationIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await conversationsService.deleteOrLeaveConversation(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  return router;
}
