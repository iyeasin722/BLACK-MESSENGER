import { NextFunction, Request, Response, Router } from 'express';
import { z } from 'zod';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { validateBody, validateParams, validateQuery } from '../../middleware/validate.middleware';
import { AppError } from '../../utils/appError';

const userIdParamSchema = z.object({ id: z.string().uuid() });

const searchUsersQuerySchema = z.object({
  q: z.string().trim().min(1).max(64),
  limit: z.coerce.number().int().min(1).max(50).default(20),
  offset: z.coerce.number().int().min(0).default(0),
});

const updateMeSchema = z.object({
  displayName: z.string().trim().min(1).max(120).optional(),
  bio: z.string().trim().max(500).optional(),
  username: z
    .string()
    .trim()
    .regex(/^[a-zA-Z0-9_]{3,32}$/)
    .toLowerCase()
    .optional(),
  avatarMediaId: z.string().uuid().nullable().optional(),
  privacyLastSeen: z.enum(['everyone', 'contacts', 'nobody']).optional(),
  privacyProfilePhoto: z.enum(['everyone', 'contacts', 'nobody']).optional(),
  privacyCalls: z.enum(['everyone', 'contacts', 'nobody']).optional(),
  preferredTheme: z.enum(['black_cyan', 'dark', 'light', 'system']).optional(),
  languageCode: z.string().trim().min(2).max(16).optional(),
});

const blockReasonSchema = z.object({
  reason: z.string().trim().max(255).optional(),
});

const reportSchema = z.object({
  reason: z.string().trim().min(2).max(64),
  details: z.string().trim().max(1000).optional(),
});

export class UsersService {
  constructor(private readonly db: Database) {}

  async searchUsers(requesterId: string, q: string, limit: number, offset: number) {
    const pattern = `%${q}%`;
    const blockedRes = await this.db.query<{ blocker_id: string; blocked_id: string }>(
      'SELECT blocker_id, blocked_id FROM blocked_users WHERE blocker_id = $1 OR blocked_id = $1',
      [requesterId],
    );
    const excludedIds = new Set<string>([requesterId]);
    for (const row of blockedRes.rows) {
      excludedIds.add(row.blocker_id);
      excludedIds.add(row.blocked_id);
    }

    const res = await this.db.query<{ id: string } & Record<string, unknown>>(
      `SELECT u.id, u.username, u.is_premium, p.display_name, p.bio, p.avatar_url
       FROM users u
       INNER JOIN user_profiles p ON p.user_id = u.id
       WHERE u.account_status = 'active'
         AND (COALESCE(u.username, '') ILIKE $1 OR p.display_name ILIKE $1)
       ORDER BY p.display_name ASC
       LIMIT $2 OFFSET $3`,
      [pattern, limit + excludedIds.size, offset],
    );

    return res.rows.filter((row) => !excludedIds.has(row.id)).slice(0, limit);
  }

  async getUserById(requesterId: string, targetUserId: string) {
    const res = await this.db.query<{
      id: string;
      username: string | null;
      is_premium: boolean;
      last_seen_at: string | null;
      display_name: string;
      bio: string;
      avatar_url: string | null;
      privacy_last_seen: string;
      privacy_profile_photo: string;
    }>(
      `SELECT u.id, u.username, u.is_premium, u.last_seen_at,
              p.display_name, p.bio, p.avatar_url,
              p.privacy_last_seen, p.privacy_profile_photo
       FROM users u
       INNER JOIN user_profiles p ON p.user_id = u.id
       WHERE u.id = $1 AND u.account_status = 'active'`,
      [targetUserId],
    );
    const row = res.rows[0];
    if (!row) {
      throw AppError.notFound('User not found', 'USER_NOT_FOUND');
    }

    const blockCheck = await this.db.query<{ blocker_id: string }>(
      `SELECT blocker_id FROM blocked_users
       WHERE (blocker_id = $1 AND blocked_id = $2)
          OR (blocker_id = $2 AND blocked_id = $1)
       LIMIT 1`,
      [requesterId, targetUserId],
    );
    const isBlocked = blockCheck.rows.length > 0;
    const isSelf = requesterId === targetUserId;

    return {
      id: row.id,
      username: row.username,
      displayName: row.display_name,
      bio: isBlocked ? '' : row.bio,
      avatarUrl: isBlocked || (!isSelf && row.privacy_profile_photo === 'nobody') ? null : row.avatar_url,
      lastSeenAt: isBlocked || (!isSelf && row.privacy_last_seen === 'nobody') ? null : row.last_seen_at,
      isPremium: row.is_premium,
      isBlocked,
    };
  }

  async updateMe(userId: string, input: z.infer<typeof updateMeSchema>) {
    return this.db.withTransaction(async (tx) => {
      if (input.username !== undefined) {
        const conflict = await tx.query<{ id: string }>(
          'SELECT id FROM users WHERE username = $1 AND id <> $2 LIMIT 1',
          [input.username, userId],
        );
        if (conflict.rows.length > 0) {
          throw AppError.conflict('Username is already taken', 'USERNAME_TAKEN');
        }
        await tx.query('UPDATE users SET username = $2, updated_at = NOW() WHERE id = $1', [
          userId,
          input.username,
        ]);
      }

      const sets: string[] = ['updated_at = NOW()'];
      const params: unknown[] = [userId];
      const addSet = (col: string, val: unknown) => {
        params.push(val);
        sets.push(`${col} = $${params.length}`);
      };

      if (input.displayName !== undefined) addSet('display_name', input.displayName);
      if (input.bio !== undefined) addSet('bio', input.bio);
      if (input.avatarMediaId !== undefined) addSet('avatar_media_id', input.avatarMediaId);
      if (input.privacyLastSeen !== undefined) addSet('privacy_last_seen', input.privacyLastSeen);
      if (input.privacyProfilePhoto !== undefined) addSet('privacy_profile_photo', input.privacyProfilePhoto);
      if (input.privacyCalls !== undefined) addSet('privacy_calls', input.privacyCalls);
      if (input.preferredTheme !== undefined) addSet('preferred_theme', input.preferredTheme);
      if (input.languageCode !== undefined) addSet('language_code', input.languageCode);

      await tx.query(
        `UPDATE user_profiles SET ${sets.join(', ')} WHERE user_id = $1`,
        params,
      );

      return this.getUserById(userId, userId);
    });
  }

  async deleteMe(userId: string): Promise<{ deleted: true }> {
    await this.db.withTransaction(async (tx) => {
      await tx.query(
        `UPDATE users
         SET account_status = 'deleted', deleted_at = NOW(), updated_at = NOW()
         WHERE id = $1`,
        [userId],
      );
      await tx.query(
        'UPDATE user_sessions SET revoked_at = NOW(), updated_at = NOW() WHERE user_id = $1 AND revoked_at IS NULL',
        [userId],
      );
      await tx.query(
        'UPDATE refresh_tokens SET revoked_at = NOW(), updated_at = NOW() WHERE user_id = $1 AND revoked_at IS NULL',
        [userId],
      );
    });
    return { deleted: true };
  }

  async blockUser(blockerId: string, blockedId: string, reason?: string): Promise<{ blocked: true }> {
    if (blockerId === blockedId) {
      throw AppError.badRequest('Cannot block yourself');
    }
    await this.db.query(
      `INSERT INTO blocked_users (blocker_id, blocked_id, reason)
       VALUES ($1, $2, $3)
       ON CONFLICT (blocker_id, blocked_id) DO UPDATE SET reason = EXCLUDED.reason, updated_at = NOW()`,
      [blockerId, blockedId, reason ?? null],
    );
    return { blocked: true };
  }

  async unblockUser(blockerId: string, blockedId: string): Promise<{ blocked: false }> {
    await this.db.query('DELETE FROM blocked_users WHERE blocker_id = $1 AND blocked_id = $2', [
      blockerId,
      blockedId,
    ]);
    return { blocked: false };
  }

  async reportUser(
    reporterId: string,
    reportedId: string,
    reason: string,
    details?: string,
  ): Promise<{ reported: true }> {
    if (reporterId === reportedId) {
      throw AppError.badRequest('Cannot report yourself');
    }
    await this.db.query(
      `INSERT INTO reported_users (reporter_id, reported_id, reason, details)
       VALUES ($1, $2, $3, $4)`,
      [reporterId, reportedId, reason, details ?? null],
    );
    return { reported: true };
  }
}

export function createUsersRouter(usersService: UsersService, config: AppConfig, db: Database): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);

  router.use(requireAuth);

  // /search must be declared before /:id
  router.get(
    '/search',
    validateQuery(searchUsersQuerySchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const { q, limit, offset } = req.query as unknown as z.infer<typeof searchUsersQuerySchema>;
        const users = await usersService.searchUsers(req.auth!.userId, q, limit, offset);
        res.json({ success: true, data: { users } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.patch(
    '/me',
    validateBody(updateMeSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const user = await usersService.updateMe(req.auth!.userId, req.body);
        res.json({ success: true, data: { user } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.delete('/me', async (req: Request, res: Response, next: NextFunction) => {
    try {
      const result = await usersService.deleteMe(req.auth!.userId);
      res.json({ success: true, data: result });
    } catch (err) {
      next(err);
    }
  });

  router.get(
    '/:id',
    validateParams(userIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const user = await usersService.getUserById(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: { user } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/:id/block',
    validateParams(userIdParamSchema),
    validateBody(blockReasonSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await usersService.blockUser(req.auth!.userId, req.params.id!, req.body.reason);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.delete(
    '/:id/block',
    validateParams(userIdParamSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await usersService.unblockUser(req.auth!.userId, req.params.id!);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/:id/report',
    validateParams(userIdParamSchema),
    validateBody(reportSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await usersService.reportUser(
          req.auth!.userId,
          req.params.id!,
          req.body.reason,
          req.body.details,
        );
        res.status(201).json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  return router;
}
