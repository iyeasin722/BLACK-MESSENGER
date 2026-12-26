import { NextFunction, Request, Response, Router } from 'express';
import { z } from 'zod';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { validateBody, validateParams, validateQuery } from '../../middleware/validate.middleware';
import { AppError } from '../../utils/appError';

const targetUserParamSchema = z.object({
  userId: z.string().uuid(),
});

const setPremiumStatusSchema = z.object({
  isPremium: z.boolean(),
});

export interface PremiumPerk {
  id: string;
  title: string;
  description: string;
  availableOnPremium: boolean;
}

export const PREMIUM_PERKS: readonly PremiumPerk[] = [
  {
    id: 'large_uploads',
    title: '4 GB Cloud Uploads',
    description: 'Send full-resolution videos, archives, and documents without compression.',
    availableOnPremium: true,
  },
  {
    id: 'hd_media_and_voice',
    title: 'HD Video & Priority Sync',
    description: 'Faster streaming, higher media bitrates, and priority download scheduling.',
    availableOnPremium: true,
  },
  {
    id: 'custom_badge_and_status',
    title: 'Premium Star Badge & Status',
    description: 'Display a verified Premium indicator across profiles, chats, and groups.',
    availableOnPremium: true,
  },
  {
    id: 'expanded_limits',
    title: 'Expanded Pins, Folders & Bio',
    description: 'Pin more chats, organize custom folders, and keep longer saved collections.',
    availableOnPremium: true,
  },
];

const listPremiumQuerySchema = z.object({
  limit: z.coerce.number().int().min(1).max(100).default(50),
  offset: z.coerce.number().int().min(0).default(0),
});

const managePremiumAccountSchema = z
  .object({
    userId: z.string().uuid().optional(),
    email: z.string().trim().email().max(255).toLowerCase().optional(),
    username: z
      .string()
      .trim()
      .regex(/^[a-zA-Z0-9_]{3,32}$/)
      .toLowerCase()
      .optional(),
    isPremium: z.boolean().default(true),
  })
  .refine(
    (data) => Boolean(data.userId || data.email || data.username),
    { message: 'Provide userId, email, or username' },
  );

export class PremiumService {
  constructor(private readonly db: Database) {}

  private async assertAdmin(actorUserId: string): Promise<void> {
    // Re-check actor role against PostgreSQL instead of trusting stale JWT claims alone.
    const actorRes = await this.db.query<{ role: string; account_status: string }>(
      'SELECT role, account_status FROM users WHERE id = $1',
      [actorUserId],
    );
    const actor = actorRes.rows[0];
    if (!actor || actor.account_status !== 'active' || actor.role !== 'admin') {
      throw AppError.forbidden('Admin role required to manage premium accounts', 'ADMIN_REQUIRED');
    }
  }

  async getStatus(userId: string) {
    const res = await this.db.query<{
      id: string;
      is_premium: boolean;
      role: string;
    }>(
      `SELECT id, is_premium, role
       FROM users
       WHERE id = $1 AND account_status = 'active'`,
      [userId],
    );

    const row = res.rows[0];
    if (!row) {
      throw AppError.notFound('User not found', 'USER_NOT_FOUND');
    }

    return {
      userId: row.id,
      isPremium: Boolean(row.is_premium),
      source: 'server_verified',
      maxUploadBytes: row.is_premium ? 4 * 1024 * 1024 * 1024 : 2 * 1024 * 1024 * 1024,
      perks: PREMIUM_PERKS,
    };
  }

  async listPremiumAccounts(actorUserId: string, limit: number, offset: number) {
    await this.assertAdmin(actorUserId);

    const res = await this.db.query<{
      id: string;
      email: string | null;
      username: string | null;
      display_name: string;
      is_premium: boolean;
      updated_at: string;
    }>(
      `SELECT u.id, u.email, u.username, COALESCE(p.display_name, '') AS display_name, u.is_premium, u.updated_at
       FROM users u
       LEFT JOIN user_profiles p ON p.user_id = u.id
       WHERE u.account_status = 'active' AND u.is_premium = TRUE
       ORDER BY u.updated_at DESC
       LIMIT $1 OFFSET $2`,
      [limit, offset],
    );

    return res.rows.map((row) => ({
      userId: row.id,
      email: row.email,
      username: row.username,
      displayName: row.display_name,
      isPremium: Boolean(row.is_premium),
      updatedAt: row.updated_at,
    }));
  }

  async setUserPremiumStatus(actorUserId: string, targetUserId: string, isPremium: boolean) {
    await this.assertAdmin(actorUserId);

    const updated = await this.db.query<{
      id: string;
      email: string | null;
      username: string | null;
      is_premium: boolean;
      updated_at: string;
    }>(
      `UPDATE users
       SET is_premium = $2, updated_at = NOW()
       WHERE id = $1 AND account_status = 'active'
       RETURNING id, email, username, is_premium, updated_at`,
      [targetUserId, isPremium],
    );

    const row = updated.rows[0];
    if (!row) {
      throw AppError.notFound('Target user not found', 'USER_NOT_FOUND');
    }

    return {
      userId: row.id,
      email: row.email,
      username: row.username,
      isPremium: Boolean(row.is_premium),
      updatedAt: row.updated_at,
    };
  }

  async setPremiumByIdentifier(
    actorUserId: string,
    identifier: z.infer<typeof managePremiumAccountSchema>,
  ) {
    await this.assertAdmin(actorUserId);

    let whereClause: string;
    let lookupValue: string;
    if (identifier.userId) {
      whereClause = 'id = $1';
      lookupValue = identifier.userId;
    } else if (identifier.email) {
      whereClause = 'LOWER(email) = LOWER($1)';
      lookupValue = identifier.email;
    } else {
      whereClause = 'LOWER(username) = LOWER($1)';
      lookupValue = identifier.username!;
    }

    const found = await this.db.query<{ id: string }>(
      `SELECT id FROM users WHERE ${whereClause} AND account_status = 'active' LIMIT 1`,
      [lookupValue],
    );
    const target = found.rows[0];
    if (!target) {
      throw AppError.notFound('Target user not found', 'USER_NOT_FOUND');
    }

    return this.setUserPremiumStatus(actorUserId, target.id, identifier.isPremium);
  }
}

export function createPremiumRouter(
  premiumService: PremiumService,
  config: AppConfig,
  db: Database,
): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);

  router.use(requireAuth);

  router.get('/', async (req: Request, res: Response, next: NextFunction) => {
    try {
      const status = await premiumService.getStatus(req.auth!.userId);
      res.json({ success: true, data: status });
    } catch (err) {
      next(err);
    }
  });

  router.get(
    '/accounts',
    validateQuery(listPremiumQuerySchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const { limit, offset } = req.query as unknown as z.infer<typeof listPremiumQuerySchema>;
        const accounts = await premiumService.listPremiumAccounts(req.auth!.userId, limit, offset);
        res.json({ success: true, data: { accounts } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/accounts',
    validateBody(managePremiumAccountSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await premiumService.setPremiumByIdentifier(req.auth!.userId, req.body);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.patch(
    '/users/:userId',
    validateParams(targetUserParamSchema),
    validateBody(setPremiumStatusSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await premiumService.setUserPremiumStatus(
          req.auth!.userId,
          req.params.userId!,
          req.body.isPremium,
        );
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  return router;
}
