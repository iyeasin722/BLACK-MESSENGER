import http from 'node:http';
import { createApp } from './app';
import { loadConfig } from './config/env';
import { createLogger } from './config/logger';
import { MigrationRunner } from './database/migrator';
import { PostgresDatabase } from './database/pool';
import { IoRedisStore } from './redis/redis.client';
import { SocketIoGateway } from './websocket/socketio.gateway';
import { WebSocketGateway } from './websocket/ws.gateway';
import { OutboxWorker } from './workers/outbox.worker';

async function bootstrap(): Promise<void> {
  const config = loadConfig();
  const logger = createLogger(config.logLevel);
  const db = new PostgresDatabase(config, logger);
  const redis = new IoRedisStore(config, logger);

  await redis.connect();
  const migrator = new MigrationRunner(db);
  const applied = await migrator.up();
  if (applied.length > 0) {
    logger.info({ applied }, 'Applied pending PostgreSQL migrations');
  }

  const { app, services } = createApp({ config, db, redis, logger });
  const server = http.createServer(app);

  const wsGateway = new WebSocketGateway(
    config,
    db,
    redis,
    services.conversationsService,
    services.messagesService,
    logger,
  );
  await wsGateway.attach(server);

  const socketIoGateway = new SocketIoGateway(
    config,
    db,
    redis,
    services.conversationsService,
    services.messagesService,
    logger,
  );
  await socketIoGateway.attach(server);

  const outboxWorker = new OutboxWorker(config, db, services.notificationsService, logger);
  outboxWorker.start();

  server.listen(config.port, config.host, () => {
    logger.info({ host: config.host, port: config.port, apiVersion: config.apiVersion }, 'BLACK SERVER listening');
  });

  let shuttingDown = false;
  const shutdown = async (signal: string) => {
    if (shuttingDown) return;
    shuttingDown = true;
    logger.info({ signal }, 'Graceful shutdown initiated');

    outboxWorker.stop();
    await socketIoGateway.close();
    await wsGateway.close();
    await new Promise<void>((resolve) => server.close(() => resolve()));
    await redis.close();
    await db.close();

    logger.info('BLACK SERVER stopped cleanly');
    process.exit(0);
  };

  process.on('SIGINT', () => void shutdown('SIGINT'));
  process.on('SIGTERM', () => void shutdown('SIGTERM'));
}

bootstrap().catch((err) => {
  console.error('Fatal BLACK SERVER startup error:', err);
  process.exit(1);
});
