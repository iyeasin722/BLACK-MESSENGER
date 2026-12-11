import { NextFunction, Request, Response, Router } from 'express';
import { z } from 'zod';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { validateBody, validateParams } from '../../middleware/validate.middleware';
import { AppError } from '../../utils/appError';

const updatePushSchema = z.object({
  pushToken: z.string().trim().min(10).max(512).optional(),
  pushProvider: z.enum(['fcm', 'apns', 'webpush', 'none']).optional(),
  notifyMessages: z.boolean().optional(),
  notifyGroups: z.boolean().optional(),
  notifyChannels: z.boolean().optional(),
  notifyCalls: z.boolean().optional(),
});

const deviceIdParamSchema = z.object({
  id: z.string().uuid(),
});

export class DevicesService {
  constructor(private readonly db: Database) {}

  async listDevices(userId: string) {
    const res = await this.db.query(
      `SELECT d.id, d.device_uid, d.device_name, d.platform, d.app_version,
              d.push_provider, d.notify_messages, d.notify_groups, d.notify_channels, d.notify_calls,
              d.last_ip, d.last_active_at, d.revoked_at,
              COUNT(s.id) AS active_sessions
       FROM user_devices d
       LEFT JOIN user_sessions s ON s.device_id = d.id AND s.revoked_at IS NULL
       WHERE d.user_id = $1 AND d.revoked_at IS NULL
       GROUP BY d.id
       ORDER BY d.last_active_at DESC`,
      [userId],
    );
    return res.rows;
  }

  async updateDevicePush(
    userId: string,
    deviceId: string,
    input: z.infer<typeof updatePushSchema>,
  ) {
    const res = await this.db.query(
      `UPDATE user_devices
       SET push_token = COALESCE($3, push_token),
           push_provider = COALESCE($4, push_provider),
           notify_messages = COALESCE($5, notify_messages),
           notify_groups = COALESCE($6, notify_groups),
           notify_channels = COALESCE($7, notify_channels),
           notify_calls = COALESCE($8, notify_calls),
           updated_at = NOW()
       WHERE id = $1 AND user_id = $2 AND revoked_at IS NULL
       RETURNING id, device_name, platform, push_provider,
                 notify_messages, notify_groups, notify_channels, notify_calls`,
      [
        deviceId,
        userId,
        input.pushToken ?? null,
        input.pushProvider ?? null,
        input.notifyMessages ?? null,
        input.notifyGroups ?? null,
        input.notifyChannels ?? null,
        input.notifyCalls ?? null,
      ],
    );
    if (!res.rows[0]) {
      throw AppError.notFound('Active device not found');
    }
    return res.rows[0];
  }

  async revokeDevice(userId: string, deviceId: string): Promise<{ revoked: true }> {
    await this.db.withTransaction(async (tx) => {
      const updated = await tx.query<{ id: string }>(
        `UPDATE user_devices
         SET revoked_at = NOW(), push_token = NULL, updated_at = NOW()
         WHERE id = $1 AND user_id = $2 AND revoked_at IS NULL
         RETURNING id`,
        [deviceId, userId],
      );
      if (!updated.rows[0]) {
        throw AppError.notFound('Device not found');
      }
      await tx.query(
        `UPDATE refresh_tokens
         SET revoked_at = NOW(), updated_at = NOW()
         WHERE user_id = $1 AND revoked_at IS NULL
           AND session_id IN (SELECT id FROM user_sessions WHERE device_id = $2)`,
        [userId, deviceId],
      );
      await tx.query(
        'UPDATE user_sessions SET revoked_at = NOW(), updated_at = NOW() WHERE device_id = $1 AND user_id = $2',
        [deviceId, userId],
      );
    });
    return { revoked: true };
  }
}

export function createDevicesRouter(devicesService: DevicesService, config: AppConfig, db: Database): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);

  router.use(requireAuth);

  router.get('/', async (req: Request, res: Response, next: NextFunction) => {
    try {
      const devices = await devicesService.listDevices(req.auth!.userId);
      res.json({ success: true, data: { devices } });
    } catch (err) {
      next(err);
    }
  });

  router.patch(
    '/current/push',
    validateBody(updatePushSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const device = await devicesService.updateDevicePush(
          req.auth!.userId,
          req.auth!.deviceId,
          req.body,
        );
        res.json({ success: true, data: { device } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.delete(
    '/:id',
    validateParams(deviceIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await devicesService.revokeDevice(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  return router;
}
