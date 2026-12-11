import { NextFunction, Request, Response } from 'express';
import { AppConfig } from '../config/env';
import { Database } from '../database/pool';
import { AppError } from '../utils/appError';
import { verifyAccessToken } from '../utils/crypto';

export function createAuthMiddleware(config: AppConfig, db: Database) {
  return async (req: Request, _res: Response, next: NextFunction): Promise<void> => {
    try {
      const header = req.headers.authorization;
      if (!header || !header.startsWith('Bearer ')) {
        throw AppError.unauthorized('Missing or invalid Authorization Bearer token');
      }
      const token = header.slice('Bearer '.length).trim();
      if (!token) {
        throw AppError.unauthorized('Empty Authorization Bearer token');
      }

      const payload = verifyAccessToken(token, config);

      // Verify session & user account remain active (not logged out / revoked / deleted)
      const sessionRes = await db.query<{
        session_id: string;
        revoked_at: string | null;
        expires_at: string;
        account_status: string;
      }>(
        `SELECT s.id AS session_id, s.revoked_at, s.expires_at, u.account_status
         FROM user_sessions s
         INNER JOIN users u ON u.id = s.user_id
         WHERE s.id = $1 AND s.user_id = $2`,
        [payload.sid, payload.sub],
      );

      const row = sessionRes.rows[0];
      if (!row || row.revoked_at !== null || row.account_status !== 'active') {
        throw AppError.unauthorized('Session has been revoked or account is inactive');
      }
      if (new Date(row.expires_at).getTime() <= Date.now()) {
        throw AppError.unauthorized('Session has expired');
      }

      req.auth = {
        userId: payload.sub,
        sessionId: payload.sid,
        deviceId: payload.did,
        role: payload.role,
      };
      next();
    } catch (error) {
      if (error instanceof AppError) {
        next(error);
        return;
      }
      next(AppError.unauthorized('Invalid or expired access token'));
    }
  };
}
