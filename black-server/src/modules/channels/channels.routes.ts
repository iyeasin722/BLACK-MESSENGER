import crypto from 'node:crypto';
import { NextFunction, Request, Response, Router } from 'express';
import { z } from 'zod';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { validateBody, validateParams } from '../../middleware/validate.middleware';
import { AppError } from '../../utils/appError';
import { ConversationsService } from '../conversations/conversations.routes';

const channelIdParamSchema = z.object({ id: z.string().uuid() });

const createChannelSchema = z.object({
  title: z.string().trim().min(1).max(160),
  username: z
    .string()
    .trim()
    .regex(/^[a-zA-Z0-9_]{4,32}$/)
    .toLowerCase()
    .optional(),
  description: z.string().trim().max(1000).default(''),
  isPublic: z.boolean().default(true),
});

export class ChannelsService {
  constructor(
    private readonly db: Database,
    private readonly conversationsService: ConversationsService,
  ) {}

  async createChannel(ownerId: string, input: z.infer<typeof createChannelSchema>) {
    return this.db.withTransaction(async (tx) => {
      if (input.username) {
        const existing = await tx.query<{ id: string }>(
          'SELECT id FROM channels WHERE username = $1 LIMIT 1',
          [input.username],
        );
        if (existing.rows.length > 0) {
          throw AppError.conflict('Channel username already taken');
        }
      }

      const conversationId = crypto.randomUUID();
      const channelId = crypto.randomUUID();

      await tx.query(
        `INSERT INTO conversations (id, type, title, created_by)
         VALUES ($1, 'channel', $2, $3)`,
        [conversationId, input.title, ownerId],
      );

      const channelRes = await tx.query(
        `INSERT INTO channels (id, conversation_id, title, username, description, owner_id, is_public, subscriber_count)
         VALUES ($1, $2, $3, $4, $5, $6, $7, 1)
         RETURNING *`,
        [
          channelId,
          conversationId,
          input.title,
          input.username ?? null,
          input.description,
          ownerId,
          input.isPublic,
        ],
      );

      await tx.query(
        `INSERT INTO conversation_members (id, conversation_id, user_id, role)
         VALUES ($1, $2, $3, 'owner')`,
        [crypto.randomUUID(), conversationId, ownerId],
      );

      await tx.query(
        `INSERT INTO channel_members (id, channel_id, user_id, role)
         VALUES ($1, $2, $3, 'owner')`,
        [crypto.randomUUID(), channelId, ownerId],
      );

      return channelRes.rows[0];
    });
  }

  async getChannel(requesterId: string, channelId: string) {
    const res = await this.db.query<{ conversation_id: string; is_public: boolean } & Record<string, unknown>>(
      'SELECT * FROM channels WHERE id = $1',
      [channelId],
    );
    const channel = res.rows[0];
    if (!channel) {
      throw AppError.notFound('Channel not found', 'CHANNEL_NOT_FOUND');
    }

    if (!channel.is_public) {
      await this.conversationsService.assertMembership(channel.conversation_id, requesterId);
    }

    const subRes = await this.db.query<{ role: string }>(
      'SELECT role FROM channel_members WHERE channel_id = $1 AND user_id = $2',
      [channelId, requesterId],
    );

    return {
      ...channel,
      isSubscribed: Boolean(subRes.rows[0]),
      myRole: subRes.rows[0]?.role ?? null,
    };
  }

  async subscribe(userId: string, channelId: string): Promise<{ subscribed: true; subscriberCount: number }> {
    const out = await this.db.withTransaction(async (tx) => {
      const res = await tx.query<{ id: string; conversation_id: string; is_public: boolean }>(
        'SELECT id, conversation_id, is_public FROM channels WHERE id = $1',
        [channelId],
      );
      const channel = res.rows[0];
      if (!channel) {
        throw AppError.notFound('Channel not found');
      }
      if (!channel.is_public) {
        throw AppError.forbidden('Private channels require an invitation');
      }

      const existing = await tx.query<{ id: string }>(
        'SELECT id FROM channel_members WHERE channel_id = $1 AND user_id = $2',
        [channelId, userId],
      );
      if (!existing.rows[0]) {
        await tx.query(
          `INSERT INTO channel_members (id, channel_id, user_id, role)
           VALUES ($1, $2, $3, 'subscriber')`,
          [crypto.randomUUID(), channelId, userId],
        );
        await tx.query(
          `INSERT INTO conversation_members (id, conversation_id, user_id, role)
           VALUES ($1, $2, $3, 'subscriber')
           ON CONFLICT (conversation_id, user_id) DO NOTHING`,
          [crypto.randomUUID(), channel.conversation_id, userId],
        );
        await tx.query(
          'UPDATE channels SET subscriber_count = subscriber_count + 1, updated_at = NOW() WHERE id = $1',
          [channelId],
        );
      }

      const updated = await tx.query<{ subscriber_count: number }>(
        'SELECT subscriber_count FROM channels WHERE id = $1',
        [channelId],
      );

      return {
        conversationId: channel.conversation_id,
        subscriberCount: updated.rows[0]?.subscriber_count ?? 1,
      };
    });

    await this.conversationsService.invalidateMembershipCache(out.conversationId, userId);
    return { subscribed: true, subscriberCount: out.subscriberCount };
  }

  async unsubscribe(userId: string, channelId: string): Promise<{ subscribed: false }> {
    const out = await this.db.withTransaction(async (tx) => {
      const res = await tx.query<{ id: string; conversation_id: string; owner_id: string }>(
        'SELECT id, conversation_id, owner_id FROM channels WHERE id = $1',
        [channelId],
      );
      const channel = res.rows[0];
      if (!channel) {
        throw AppError.notFound('Channel not found');
      }
      if (channel.owner_id === userId) {
        throw AppError.badRequest('Channel owner cannot unsubscribe without transferring ownership');
      }

      const deleted = await tx.query<{ id: string }>(
        'DELETE FROM channel_members WHERE channel_id = $1 AND user_id = $2 RETURNING id',
        [channelId, userId],
      );
      if (deleted.rows[0]) {
        await tx.query('DELETE FROM conversation_members WHERE conversation_id = $1 AND user_id = $2', [
          channel.conversation_id,
          userId,
        ]);
        await tx.query(
          'UPDATE channels SET subscriber_count = GREATEST(0, subscriber_count - 1), updated_at = NOW() WHERE id = $1',
          [channelId],
        );
      }
      return { conversationId: channel.conversation_id };
    });

    await this.conversationsService.invalidateMembershipCache(out.conversationId, userId);
    return { subscribed: false };
  }
}

export function createChannelsRouter(
  channelsService: ChannelsService,
  config: AppConfig,
  db: Database,
): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);

  router.use(requireAuth);

  router.post(
    '/',
    validateBody(createChannelSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const channel = await channelsService.createChannel(req.auth!.userId, req.body);
        res.status(201).json({ success: true, data: { channel } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.get(
    '/:id',
    validateParams(channelIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const channel = await channelsService.getChannel(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: { channel } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/:id/subscribe',
    validateParams(channelIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await channelsService.subscribe(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.delete(
    '/:id/subscribe',
    validateParams(channelIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await channelsService.unsubscribe(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  return router;
}
