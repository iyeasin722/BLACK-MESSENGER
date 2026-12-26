import crypto from 'node:crypto';
import fs from 'node:fs/promises';
import http from 'node:http';
import os from 'node:os';
import path from 'node:path';
import { DataType, IMemoryDb, newDb } from 'pg-mem';
import { QueryResultRow } from 'pg';
import { createApp } from '../../src/app';
import { AppConfig, loadConfig } from '../../src/config/env';
import { createLogger } from '../../src/config/logger';
import { MigrationRunner } from '../../src/database/migrator';
import { Database, DbClient, QueryResultLike } from '../../src/database/pool';
import { OtpDeliveryProvider, OtpDispatchPayload } from '../../src/modules/auth/auth.service';
import { PushDispatchMessage, PushProvider } from '../../src/modules/notifications/notifications.routes';
import { PubSubHandler, RedisStore } from '../../src/redis/redis.client';
import { SocketIoGateway } from '../../src/websocket/socketio.gateway';
import { WebSocketGateway } from '../../src/websocket/ws.gateway';
import { OutboxWorker } from '../../src/workers/outbox.worker';

export class PgMemDatabase implements Database {
  public readonly mem: IMemoryDb;
  private readonly adapter: { Pool: new () => { query: (text: string, params?: unknown[]) => Promise<{ rows: unknown[]; rowCount: number }>; connect: () => Promise<{ query: (text: string, params?: unknown[]) => Promise<{ rows: unknown[]; rowCount: number }>; release: () => void }> } };
  private readonly pool: { query: (text: string, params?: unknown[]) => Promise<{ rows: unknown[]; rowCount: number }>; connect: () => Promise<{ query: (text: string, params?: unknown[]) => Promise<{ rows: unknown[]; rowCount: number }>; release: () => void }> };

  constructor() {
    this.mem = newDb({ autoCreateForeignKeyIndices: true });
    this.mem.public.registerFunction({
      name: 'gen_random_uuid',
      returns: DataType.uuid,
      impure: true,
      implementation: () => crypto.randomUUID(),
    });
    this.adapter = this.mem.adapters.createPg();
    this.pool = new this.adapter.Pool();
  }

  async query<T extends QueryResultRow = Record<string, unknown>>(
    text: string,
    params: readonly unknown[] = [],
  ): Promise<QueryResultLike<T>> {
    const res = await this.pool.query(text, params as unknown[]);
    return {
      rows: (res.rows ?? []) as T[],
      rowCount: res.rowCount ?? (res.rows ? res.rows.length : 0),
    };
  }

  async withTransaction<T>(fn: (client: DbClient) => Promise<T>): Promise<T> {
    const client = await this.pool.connect();
    try {
      await client.query('BEGIN');
      const wrapped: DbClient = {
        query: async <R extends QueryResultRow = Record<string, unknown>>(
          text: string,
          params: readonly unknown[] = [],
        ) => {
          const res = await client.query(text, params as unknown[]);
          return {
            rows: (res.rows ?? []) as R[],
            rowCount: res.rowCount ?? (res.rows ? res.rows.length : 0),
          };
        },
      };
      const result = await fn(wrapped);
      await client.query('COMMIT');
      return result;
    } catch (error) {
      try {
        await client.query('ROLLBACK');
      } catch {
        // ignore
      }
      throw error;
    } finally {
      client.release();
    }
  }

  async healthCheck(): Promise<boolean> {
    const res = await this.query<{ ok: number }>('SELECT 1 AS ok');
    return res.rows[0]?.ok === 1;
  }

  async close(): Promise<void> {
    return Promise.resolve();
  }
}

export class InMemoryRedisStore implements RedisStore {
  private readonly kv = new Map<string, { value: string; expiresAt?: number }>();
  private readonly sets = new Map<string, Set<string>>();
  private readonly channels = new Map<string, Set<PubSubHandler>>();

  async get(key: string): Promise<string | null> {
    const entry = this.kv.get(key);
    if (!entry) return null;
    if (entry.expiresAt && entry.expiresAt <= Date.now()) {
      this.kv.delete(key);
      return null;
    }
    return entry.value;
  }

  async set(key: string, value: string, ttlSeconds?: number): Promise<void> {
    this.kv.set(key, {
      value,
      expiresAt: ttlSeconds ? Date.now() + ttlSeconds * 1000 : undefined,
    });
  }

  async del(key: string): Promise<void> {
    this.kv.delete(key);
  }

  async incrWithTtl(key: string, ttlSeconds: number): Promise<number> {
    const existing = await this.get(key);
    const next = (existing ? Number.parseInt(existing, 10) : 0) + 1;
    await this.set(key, String(next), ttlSeconds);
    return next;
  }

  async sadd(key: string, member: string): Promise<void> {
    let set = this.sets.get(key);
    if (!set) {
      set = new Set();
      this.sets.set(key, set);
    }
    set.add(member);
  }

  async srem(key: string, member: string): Promise<void> {
    this.sets.get(key)?.delete(member);
  }

  async smembers(key: string): Promise<string[]> {
    return Array.from(this.sets.get(key) ?? []);
  }

  async publish(channel: string, payload: string): Promise<void> {
    const listeners = this.channels.get(channel);
    if (!listeners) return;
    for (const handler of listeners) {
      await handler(channel, payload);
    }
  }

  async subscribe(channel: string, handler: PubSubHandler): Promise<void> {
    let listeners = this.channels.get(channel);
    if (!listeners) {
      listeners = new Set();
      this.channels.set(channel, listeners);
    }
    listeners.add(handler);
  }

  async ping(): Promise<boolean> {
    return true;
  }

  async close(): Promise<void> {
    this.kv.clear();
    this.sets.clear();
    this.channels.clear();
  }
}

export class OtpCaptureProvider implements OtpDeliveryProvider {
  public readonly dispatched: OtpDispatchPayload[] = [];

  async deliver(payload: OtpDispatchPayload): Promise<void> {
    this.dispatched.push(payload);
  }

  latestFor(target: string, purpose?: OtpDispatchPayload['purpose']): OtpDispatchPayload | undefined {
    const filtered = this.dispatched.filter(
      (item) => item.target === target && (!purpose || item.purpose === purpose),
    );
    return filtered[filtered.length - 1];
  }
}

export class PushCaptureProvider implements PushProvider {
  public readonly sent: PushDispatchMessage[] = [];

  async send(message: PushDispatchMessage): Promise<boolean> {
    this.sent.push(message);
    return true;
  }
}

export interface TestServerContext {
  baseUrl: string;
  wsUrl: string;
  socketIoUrl: string;
  db: PgMemDatabase;
  redis: InMemoryRedisStore;
  config: AppConfig;
  otpCapture: OtpCaptureProvider;
  pushCapture: PushCaptureProvider;
  outboxWorker: OutboxWorker;
  wsGateway: WebSocketGateway;
  socketIoGateway: SocketIoGateway;
  uploadsDir: string;
  close(): Promise<void>;
}

export async function createTestServer(): Promise<TestServerContext> {
  const uploadsDir = await fs.mkdtemp(path.join(os.tmpdir(), 'black-server-uploads-'));
  const config = loadConfig({
    NODE_ENV: 'test',
    PORT: '0',
    LOG_LEVEL: 'silent',
    CORS_ORIGINS: 'http://localhost:3000',
    MEDIA_LOCAL_DIR: uploadsDir,
    WS_HEARTBEAT_INTERVAL_MS: '60000',
  });

  const logger = createLogger('silent');
  const db = new PgMemDatabase();
  const migrator = new MigrationRunner(db, path.resolve(process.cwd(), 'migrations'));
  await migrator.up();

  const redis = new InMemoryRedisStore();
  const otpCapture = new OtpCaptureProvider();
  const pushCapture = new PushCaptureProvider();

  const { app, services } = createApp({
    config,
    db,
    redis,
    logger,
    otpProvider: otpCapture,
    pushProvider: pushCapture,
  });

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

  await new Promise<void>((resolve) => {
    server.listen(0, '127.0.0.1', () => resolve());
  });

  const addr = server.address();
  if (!addr || typeof addr === 'string') {
    throw new Error('Failed to bind ephemeral test port');
  }

  const baseUrl = `http://127.0.0.1:${addr.port}`;
  const wsUrl = `ws://127.0.0.1:${addr.port}/ws`;
  const socketIoUrl = baseUrl;

  return {
    baseUrl,
    wsUrl,
    socketIoUrl,
    db,
    redis,
    config,
    otpCapture,
    pushCapture,
    outboxWorker,
    wsGateway,
    socketIoGateway,
    uploadsDir,
    close: async () => {
      outboxWorker.stop();
      await socketIoGateway.close();
      await wsGateway.close();
      await new Promise<void>((resolve) => server.close(() => resolve()));
      await redis.close();
      await db.close();
      await fs.rm(uploadsDir, { recursive: true, force: true });
    },
  };
}
