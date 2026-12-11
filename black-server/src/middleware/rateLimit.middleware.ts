import { NextFunction, Request, Response } from 'express';
import { RedisStore } from '../redis/redis.client';
import { AppError } from '../utils/appError';

export interface RateLimitOptions {
  keyPrefix: string;
  windowSeconds: number;
  maxRequests: number;
}

export function createRedisRateLimiter(redis: RedisStore, options: RateLimitOptions) {
  return async (req: Request, res: Response, next: NextFunction): Promise<void> => {
    try {
      const identity = req.auth?.userId ?? req.ip ?? 'unknown';
      const bucketKey = `rl:${options.keyPrefix}:${identity}`;
      const count = await redis.incrWithTtl(bucketKey, options.windowSeconds);
      const remaining = Math.max(0, options.maxRequests - count);

      res.setHeader('X-RateLimit-Limit', String(options.maxRequests));
      res.setHeader('X-RateLimit-Remaining', String(remaining));

      if (count > options.maxRequests) {
        next(AppError.tooManyRequests());
        return;
      }
      next();
    } catch {
      // Fail open on transient Redis issues while preserving availability
      next();
    }
  };
}
