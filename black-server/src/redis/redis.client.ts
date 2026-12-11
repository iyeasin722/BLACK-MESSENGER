import Redis from 'ioredis';
import { Logger } from 'pino';
import { AppConfig } from '../config/env';

export type PubSubHandler = (channel: string, message: string) => void | Promise<void>;

export interface RedisStore {
  get(key: string): Promise<string | null>;
  set(key: string, value: string, ttlSeconds?: number): Promise<void>;
  del(key: string): Promise<void>;
  incrWithTtl(key: string, ttlSeconds: number): Promise<number>;
  sadd(key: string, member: string): Promise<void>;
  srem(key: string, member: string): Promise<void>;
  smembers(key: string): Promise<string[]>;
  publish(channel: string, payload: string): Promise<void>;
  subscribe(channel: string, handler: PubSubHandler): Promise<void>;
  ping(): Promise<boolean>;
  close(): Promise<void>;
}

export class IoRedisStore implements RedisStore {
  private readonly cmd: Redis;
  private readonly sub: Redis;
  private readonly prefix: string;
  private readonly handlers = new Map<string, Set<PubSubHandler>>();

  constructor(config: AppConfig, private readonly logger: Logger) {
    this.prefix = config.redisKeyPrefix;
    this.cmd = new Redis(config.redisUrl, {
      maxRetriesPerRequest: 3,
      enableReadyCheck: true,
      lazyConnect: true,
    });
    this.sub = new Redis(config.redisUrl, {
      maxRetriesPerRequest: 3,
      enableReadyCheck: true,
      lazyConnect: true,
    });

    this.cmd.on('error', (err) => this.logger.warn({ err }, 'Redis command client error'));
    this.sub.on('error', (err) => this.logger.warn({ err }, 'Redis subscriber client error'));

    this.sub.on('message', (channel, message) => {
      const stripped = channel.startsWith(this.prefix) ? channel.slice(this.prefix.length) : channel;
      const listeners = this.handlers.get(stripped);
      if (!listeners) return;
      for (const listener of listeners) {
        Promise.resolve(listener(stripped, message)).catch((err) => {
          this.logger.error({ err, channel: stripped }, 'Redis Pub/Sub handler error');
        });
      }
    });
  }

  async connect(): Promise<void> {
    await Promise.all([this.cmd.connect(), this.sub.connect()]);
  }

  private k(key: string): string {
    return `${this.prefix}${key}`;
  }

  async get(key: string): Promise<string | null> {
    return this.cmd.get(this.k(key));
  }

  async set(key: string, value: string, ttlSeconds?: number): Promise<void> {
    if (ttlSeconds && ttlSeconds > 0) {
      await this.cmd.set(this.k(key), value, 'EX', ttlSeconds);
    } else {
      await this.cmd.set(this.k(key), value);
    }
  }

  async del(key: string): Promise<void> {
    await this.cmd.del(this.k(key));
  }

  async incrWithTtl(key: string, ttlSeconds: number): Promise<number> {
    const fullKey = this.k(key);
    const count = await this.cmd.incr(fullKey);
    if (count === 1 && ttlSeconds > 0) {
      await this.cmd.expire(fullKey, ttlSeconds);
    }
    return count;
  }

  async sadd(key: string, member: string): Promise<void> {
    await this.cmd.sadd(this.k(key), member);
  }

  async srem(key: string, member: string): Promise<void> {
    await this.cmd.srem(this.k(key), member);
  }

  async smembers(key: string): Promise<string[]> {
    return this.cmd.smembers(this.k(key));
  }

  async publish(channel: string, payload: string): Promise<void> {
    await this.cmd.publish(this.k(channel), payload);
  }

  async subscribe(channel: string, handler: PubSubHandler): Promise<void> {
    const fullChannel = this.k(channel);
    let set = this.handlers.get(channel);
    if (!set) {
      set = new Set();
      this.handlers.set(channel, set);
      await this.sub.subscribe(fullChannel);
    }
    set.add(handler);
  }

  async ping(): Promise<boolean> {
    const res = await this.cmd.ping();
    return res === 'PONG';
  }

  async close(): Promise<void> {
    await Promise.allSettled([this.cmd.quit(), this.sub.quit()]);
  }
}
