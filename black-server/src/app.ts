import cors from 'cors';
import express, { Express, NextFunction, Request, Response } from 'express';
import helmet from 'helmet';
import { Logger } from 'pino';
import pinoHttp from 'pino-http';
import { AppConfig } from './config/env';
import { Database } from './database/pool';
import { createAuthMiddleware } from './middleware/auth.middleware';
import { createErrorMiddleware, notFoundHandler } from './middleware/error.middleware';
import { createRedisRateLimiter } from './middleware/rateLimit.middleware';
import { requestIdMiddleware } from './middleware/requestId.middleware';
import { AuthService, LoggingOtpDeliveryProvider, OtpDeliveryProvider } from './modules/auth/auth.service';
import { createAuthRouter } from './modules/auth/auth.routes';
import { ChannelsService, createChannelsRouter } from './modules/channels/channels.routes';
import { ConversationsService, createConversationsRouter } from './modules/conversations/conversations.routes';
import { createDevicesRouter, DevicesService } from './modules/devices/devices.routes';
import { createGroupsRouter, GroupsService } from './modules/groups/groups.routes';
import { createMediaRouter, MediaService } from './modules/media/media.routes';
import { createMediaStorage, MediaStorageAdapter } from './modules/media/media.storage';
import {
  attachConversationMessagesRoute,
  createMessagesRouter,
  MessagesService,
} from './modules/messages/messages.routes';
import {
  createNotificationsRouter,
  FcmPushProvider,
  NotificationsService,
  PushProvider,
} from './modules/notifications/notifications.routes';
import { createPremiumRouter, PremiumService } from './modules/premium/premium.routes';
import { createUsersRouter, UsersService } from './modules/users/users.routes';
import { RedisStore } from './redis/redis.client';
import { ModularExtensionsService } from './services/extensions.service';
import { AppError } from './utils/appError';

export interface AppDependencies {
  config: AppConfig;
  db: Database;
  redis: RedisStore;
  logger: Logger;
  otpProvider?: OtpDeliveryProvider;
  pushProvider?: PushProvider;
  mediaStorage?: MediaStorageAdapter;
}

export interface BuiltApplication {
  app: Express;
  services: {
    authService: AuthService;
    usersService: UsersService;
    devicesService: DevicesService;
    conversationsService: ConversationsService;
    messagesService: MessagesService;
    groupsService: GroupsService;
    channelsService: ChannelsService;
    mediaService: MediaService;
    notificationsService: NotificationsService;
    premiumService: PremiumService;
    extensionsService: ModularExtensionsService;
  };
}

export function createApp(deps: AppDependencies): BuiltApplication {
  const { config, db, redis, logger } = deps;
  const app = express();

  if (config.trustProxy) {
    app.set('trust proxy', 1);
  }

  app.use(requestIdMiddleware);
  app.use(
    helmet({
      crossOriginResourcePolicy: { policy: 'cross-origin' },
    }),
  );

  app.use(
    cors({
      origin: (origin, callback) => {
        if (!origin) {
          callback(null, true);
          return;
        }
        if (config.corsOrigins.includes(origin)) {
          callback(null, true);
          return;
        }
        callback(AppError.forbidden('Origin not allowed by CORS policy', 'CORS_FORBIDDEN'));
      },
      credentials: true,
      methods: ['GET', 'POST', 'PATCH', 'PUT', 'DELETE', 'OPTIONS'],
      allowedHeaders: ['Content-Type', 'Authorization', 'X-Request-Id'],
    }),
  );

  if (config.nodeEnv !== 'test') {
    app.use(
      pinoHttp({
        logger,
        genReqId: (req) => (req as Request).requestId,
      }),
    );
  }

  app.use(express.json({ limit: '2mb' }));
  app.use(express.urlencoded({ extended: true, limit: '2mb' }));

  const globalRateLimiter = createRedisRateLimiter(redis, {
    keyPrefix: 'global',
    windowSeconds: 60,
    maxRequests: 300,
  });
  app.use(globalRateLimiter);

  // Health & readiness endpoints
  app.get('/health', (_req: Request, res: Response) => {
    res.json({
      success: true,
      service: 'black-server',
      brand: 'BLACK MESSENGER',
      status: 'ok',
      timestamp: new Date().toISOString(),
    });
  });

  app.get('/ready', async (_req: Request, res: Response, next: NextFunction) => {
    try {
      const [dbOk, redisOk] = await Promise.all([db.healthCheck(), redis.ping()]);
      if (!dbOk || !redisOk) {
        res.status(503).json({
          success: false,
          status: 'degraded',
          checks: { postgres: dbOk, redis: redisOk },
        });
        return;
      }
      res.json({
        success: true,
        status: 'ready',
        checks: { postgres: dbOk, redis: redisOk },
      });
    } catch (err) {
      next(err);
    }
  });

  // Wire services
  const otpProvider = deps.otpProvider ?? new LoggingOtpDeliveryProvider(logger);
  const pushProvider = deps.pushProvider ?? new FcmPushProvider(config, logger);
  const storage = deps.mediaStorage ?? createMediaStorage(config);

  const authService = new AuthService(db, config, otpProvider);
  const usersService = new UsersService(db);
  const devicesService = new DevicesService(db);
  const conversationsService = new ConversationsService(db, redis);
  const messagesService = new MessagesService(db, redis, conversationsService);
  const groupsService = new GroupsService(db, conversationsService);
  const channelsService = new ChannelsService(db, conversationsService);
  const mediaService = new MediaService(db, config, storage, conversationsService);
  const notificationsService = new NotificationsService(db, pushProvider);
  const premiumService = new PremiumService(db);
  const extensionsService = new ModularExtensionsService(db, conversationsService);

  // Versioned /api/v1 routers
  const api = express.Router();
  const conversationsRouter = createConversationsRouter(conversationsService, config, db);
  attachConversationMessagesRoute(conversationsRouter, messagesService);

  api.use('/auth', createAuthRouter(authService, config, db, redis));
  api.use('/users', createUsersRouter(usersService, config, db));
  api.use('/devices', createDevicesRouter(devicesService, config, db));
  api.use('/conversations', conversationsRouter);
  api.use('/messages', createMessagesRouter(messagesService, config, db));
  api.use('/groups', createGroupsRouter(groupsService, config, db));
  api.use('/channels', createChannelsRouter(channelsService, config, db));
  api.use('/media', createMediaRouter(mediaService, config, db));
  api.use('/notifications', createNotificationsRouter(notificationsService, config, db));
  api.use('/premium', createPremiumRouter(premiumService, config, db));

  const requireAuth = createAuthMiddleware(config, db);
  api.get('/capabilities', requireAuth, async (req: Request, res: Response, next: NextFunction) => {
    try {
      const capabilities = await extensionsService.getAccountCapabilities(req.auth!.userId);
      res.json({ success: true, data: capabilities });
    } catch (err) {
      next(err);
    }
  });
  api.post('/saved-messages', requireAuth, async (req: Request, res: Response, next: NextFunction) => {
    try {
      const conversation = await extensionsService.getOrCreateSavedMessages(req.auth!.userId);
      res.json({ success: true, data: { conversation } });
    } catch (err) {
      next(err);
    }
  });

  app.use(`/api/${config.apiVersion}`, api);
  app.use(notFoundHandler);
  app.use(createErrorMiddleware(logger));

  return {
    app,
    services: {
      authService,
      usersService,
      devicesService,
      conversationsService,
      messagesService,
      groupsService,
      channelsService,
      mediaService,
      notificationsService,
      premiumService,
      extensionsService,
    },
  };
}
