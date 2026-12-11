import { NextFunction, Request, Response, Router } from 'express';
import { AppConfig } from '../../config/env';
import { Database } from '../../database/pool';
import { createAuthMiddleware } from '../../middleware/auth.middleware';
import { createRedisRateLimiter } from '../../middleware/rateLimit.middleware';
import { validateBody } from '../../middleware/validate.middleware';
import { RedisStore } from '../../redis/redis.client';
import {
  forgotPasswordSchema,
  loginSchema,
  logoutSchema,
  refreshSchema,
  registerSchema,
  resetPasswordSchema,
  verifyOtpSchema,
} from './auth.schemas';
import { AuthService } from './auth.service';

export function createAuthRouter(
  authService: AuthService,
  config: AppConfig,
  db: Database,
  redis: RedisStore,
): Router {
  const router = Router();
  const requireAuth = createAuthMiddleware(config, db);
  const authRateLimit = createRedisRateLimiter(redis, {
    keyPrefix: 'auth',
    windowSeconds: 60,
    maxRequests: 25,
  });

  const meta = (req: Request) => ({
    ipAddress: req.ip,
    userAgent: req.headers['user-agent'],
  });

  router.post(
    '/register',
    authRateLimit,
    validateBody(registerSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await authService.register(req.body, meta(req));
        res.status(201).json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/login',
    authRateLimit,
    validateBody(loginSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await authService.login(req.body, meta(req));
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/verify-otp',
    authRateLimit,
    validateBody(verifyOtpSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await authService.verifyOtp(req.body, meta(req));
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/refresh',
    authRateLimit,
    validateBody(refreshSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const tokens = await authService.refreshTokens(req.body);
        res.json({ success: true, data: { tokens } });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/logout',
    requireAuth,
    validateBody(logoutSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await authService.logout(req.auth!, req.body);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/forgot-password',
    authRateLimit,
    validateBody(forgotPasswordSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await authService.forgotPassword(req.body);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.post(
    '/reset-password',
    authRateLimit,
    validateBody(resetPasswordSchema),
    async (req: Request, res: Response, next: NextFunction) => {
      try {
        const result = await authService.resetPassword(req.body);
        res.json({ success: true, data: result });
      } catch (err) {
        next(err);
      }
    },
  );

  router.get('/me', requireAuth, async (req: Request, res: Response, next: NextFunction) => {
    try {
      const user = await authService.getMe(req.auth!.userId);
      res.json({
        success: true,
        data: {
          user,
          sessionId: req.auth!.sessionId,
          deviceId: req.auth!.deviceId,
        },
      });
    } catch (err) {
      next(err);
    }
  });

  return router;
}
