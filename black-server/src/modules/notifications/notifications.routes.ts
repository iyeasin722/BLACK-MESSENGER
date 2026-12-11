import crypto from 'node:crypto';
import { NextFunction, Request, Response, Router } from 'express';
import { Logger } from 'pino';
import { z } from 'zod';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { validateParams, validateQuery } from '../../middleware/validate.middleware';
import { AppError } from '../../utils/appError';

const notificationIdParamSchema = z.object({ id: z.string().uuid() });
const listNotificationsQuery = z.object({
  limit: z.coerce.number().int().min(1).max(100).default(30),
  offset: z.coerce.number().int().min(0).default(0),
});

export interface PushDispatchMessage {
  token: string;
  title: string;
  body: string;
  data: Record<string, string>;
}

export interface PushProvider {
  send(message: PushDispatchMessage): Promise<boolean>;
}

export class FcmPushProvider implements PushProvider {
  constructor(
    private readonly config: AppConfig,
    private readonly logger: Logger,
  ) {}

  async send(message: PushDispatchMessage): Promise<boolean> {
    if (this.config.fcmProjectId && this.config.fcmAccessToken) {
      const endpoint = `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(this.config.fcmProjectId)}/messages:send`;
      const response = await fetch(endpoint, {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${this.config.fcmAccessToken}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({
          message: {
            token: message.token,
            notification: {
              title: message.title,
              body: message.body,
            },
            data: message.data,
          },
        }),
      });
      if (!response.ok) {
        this.logger.warn({ status: response.status }, 'FCM v1 delivery returned non-2xx');
        return false;
      }
      return true;
    }

    // No FCM credentials configured in current environment; record notification in DB cleanly
    this.logger.debug('FCM credentials not configured; skipped external push transport');
    return false;
  }
}

export class NotificationsService {
  constructor(
    private readonly db: Database,
    private readonly pushProvider: PushProvider,
  ) {}

  async createAndDispatchForConversation(input: {
    senderId: string;
    conversationId: string;
    messageId: string;
    preview: string;
  }): Promise<number> {
    const convRes = await this.db.query<{ type: string; title: string | null }>(
      'SELECT type, title FROM conversations WHERE id = $1',
      [input.conversationId],
    );
    const conv = convRes.rows[0];
    if (!conv) return 0;

    const notifType: 'message' | 'group' | 'channel' =
      conv.type === 'group' ? 'group' : conv.type === 'channel' ? 'channel' : 'message';

    const membersRes = await this.db.query<{ user_id: string; is_muted: boolean }>(
      `SELECT user_id, is_muted
       FROM conversation_members
       WHERE conversation_id = $1 AND user_id <> $2`,
      [input.conversationId, input.senderId],
    );

    let sentCount = 0;
    for (const member of membersRes.rows) {
      if (member.is_muted) continue;

      const prefCol =
        notifType === 'group'
          ? 'notify_groups'
          : notifType === 'channel'
            ? 'notify_channels'
            : 'notify_messages';

      const deviceRes = await this.db.query<{ push_token: string | null }>(
        `SELECT push_token FROM user_devices
         WHERE user_id = $1 AND revoked_at IS NULL AND push_token IS NOT NULL AND ${prefCol} = TRUE`,
        [member.user_id],
      );

      const notifId = crypto.randomUUID();
      const title = conv.title || 'BLACK MESSENGER';
      const body = input.preview.slice(0, 200) || 'New attachment';

      let delivered = false;
      for (const dev of deviceRes.rows) {
        if (dev.push_token) {
          const ok = await this.pushProvider.send({
            token: dev.push_token,
            title,
            body,
            data: {
              conversationId: input.conversationId,
              messageId: input.messageId,
              type: notifType,
            },
          });
          if (ok) delivered = true;
        }
      }

      await this.db.query(
        `INSERT INTO notifications (
           id, user_id, conversation_id, message_id, notification_type,
           title, body, payload, delivery_status, sent_at
         ) VALUES ($1, $2, $3, $4, $5, $6, $7, $8::jsonb, $9, $10)`,
        [
          notifId,
          member.user_id,
          input.conversationId,
          input.messageId,
          notifType,
          title,
          body,
          JSON.stringify({ conversationId: input.conversationId, messageId: input.messageId }),
          delivered ? 'sent' : 'pending',
          delivered ? new Date().toISOString() : null,
        ],
      );
      sentCount += 1;
    }

    return sentCount;
  }

  async listForUser(userId: string, limit: number, offset: number) {
    const res = await this.db.query(
      `SELECT id, conversation_id, message_id, notification_type, title, body, payload,
              delivery_status, read_at, sent_at, created_at
       FROM notifications
       WHERE user_id = $1
       ORDER BY created_at DESC
       LIMIT $2 OFFSET $3`,
      [userId, limit, offset],
    );
    return res.rows;
  }

  async markRead(userId: string, notificationId: string) {
    const res = await this.db.query(
      `UPDATE notifications
       SET delivery_status = 'read', read_at = NOW(), updated_at = NOW()
       WHERE id = $1 AND user_id = $2
       RETURNING *`,
      [notificationId, userId],
    );
    if (!res.rows[0]) {
      throw AppError.notFound('Notification not found');
    }
    return res.rows[0];
  }
}

export function createNotificationsRouter(
  notificationsService: NotificationsService,
  config: AppConfig,
  db: Database,
): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);

  router.use(requireAuth);

  router.get(
    '/',
    validateQuery(listNotificationsQuery),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const { limit, offset } = req.query as unknown as z.infer<typeof listNotificationsQuery>;
        const notifications = await notificationsService.listForUser(req.auth!.userId, limit, offset);
        res.json({ success: true, data: { notifications } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/:id/read',
    validateParams(notificationIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const notification = await notificationsService.markRead(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: { notification } });
      } catch (err) {
        next(err);
      }
    },
  );

  return router;
}
