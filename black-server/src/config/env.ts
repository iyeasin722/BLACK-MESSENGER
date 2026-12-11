import crypto from 'node:crypto';
import path from 'node:path';
import dotenv from 'dotenv';

dotenv.config();

export interface AppConfig {
  nodeEnv: 'development' | 'test' | 'production';
  port: number;
  host: string;
  apiVersion: string;
  logLevel: string;
  trustProxy: boolean;
  corsOrigins: string[];
  databaseUrl: string;
  pgPoolMax: number;
  pgIdleTimeoutMs: number;
  pgConnectionTimeoutMs: number;
  pgSsl: boolean;
  pgSslRejectUnauthorized: boolean;
  redisUrl: string;
  redisKeyPrefix: string;
  jwtAccessSecret: string;
  jwtRefreshSecret: string;
  jwtAccessTtlSeconds: number;
  jwtRefreshTtlDays: number;
  otpHmacSecret: string;
  otpTtlSeconds: number;
  passwordResetTtlSeconds: number;
  mediaStorageProvider: 'local' | 's3' | 'r2';
  mediaLocalDir: string;
  mediaMaxFileBytes: number;
  mediaSignedUrlTtlSeconds: number;
  s3Bucket: string;
  s3Region: string;
  s3Endpoint: string;
  s3AccessKeyId: string;
  s3SecretAccessKey: string;
  s3ForcePathStyle: boolean;
  fcmProjectId: string;
  fcmServerKey: string;
  fcmAccessToken: string;
  outboxPollIntervalMs: number;
  outboxBatchSize: number;
  outboxMaxRetries: number;
  wsHeartbeatIntervalMs: number;
  wsClientTimeoutMs: number;
}

const parsePositiveInt = (raw: string | undefined, fallback: number): number => {
  if (!raw) return fallback;
  const parsed = Number.parseInt(raw, 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
};

const parseNodeEnv = (raw: string | undefined): 'development' | 'test' | 'production' => {
  if (raw === 'production' || raw === 'test') return raw;
  return 'development';
};

const resolveRuntimeSecret = (envValue: string | undefined, name: string, nodeEnv: string): string => {
  const trimmed = envValue?.trim();
  if (trimmed && trimmed.length >= 16) {
    return trimmed;
  }
  if (nodeEnv === 'production') {
    throw new Error(`Missing or weak required secret environment variable: ${name}`);
  }
  return crypto.randomBytes(48).toString('hex');
};

export function loadConfig(env: NodeJS.ProcessEnv = process.env): AppConfig {
  const nodeEnv = parseNodeEnv(env.NODE_ENV);
  const rawProvider = env.MEDIA_STORAGE_PROVIDER?.trim().toLowerCase();
  const mediaStorageProvider: 'local' | 's3' | 'r2' =
    rawProvider === 's3' || rawProvider === 'r2' ? rawProvider : 'local';

  const pgSsl = env.PG_SSL === 'true';
  if (nodeEnv === 'production' && pgSsl && env.PG_SSL_REJECT_UNAUTHORIZED === 'false') {
    throw new Error('PG_SSL_REJECT_UNAUTHORIZED cannot be disabled in production');
  }
  const pgSslRejectUnauthorized =
    nodeEnv === 'production' ? true : env.PG_SSL_REJECT_UNAUTHORIZED !== 'false';

  const corsOrigins = (env.CORS_ORIGINS ?? 'http://localhost:3000,http://localhost:8080')
    .split(',')
    .map((origin) => origin.trim())
    .filter((origin) => origin.length > 0 && origin !== '*');

  return {
    nodeEnv,
    port: parsePositiveInt(env.PORT, 8080),
    host: env.HOST?.trim() || '0.0.0.0',
    apiVersion: env.API_VERSION?.trim() || 'v1',
    logLevel: env.LOG_LEVEL?.trim() || (nodeEnv === 'test' ? 'silent' : 'info'),
    trustProxy: env.TRUST_PROXY === 'true',
    corsOrigins,
    databaseUrl:
      env.DATABASE_URL?.trim() || 'postgresql://black_user:black_dev_password@localhost:5432/black_messenger',
    pgPoolMax: parsePositiveInt(env.PG_POOL_MAX, 20),
    pgIdleTimeoutMs: parsePositiveInt(env.PG_IDLE_TIMEOUT_MS, 30_000),
    pgConnectionTimeoutMs: parsePositiveInt(env.PG_CONNECTION_TIMEOUT_MS, 5_000),
    pgSsl,
    pgSslRejectUnauthorized,
    redisUrl: env.REDIS_URL?.trim() || 'redis://localhost:6379',
    redisKeyPrefix: env.REDIS_KEY_PREFIX?.trim() || 'black:',
    jwtAccessSecret: resolveRuntimeSecret(env.JWT_ACCESS_SECRET, 'JWT_ACCESS_SECRET', nodeEnv),
    jwtRefreshSecret: resolveRuntimeSecret(env.JWT_REFRESH_SECRET, 'JWT_REFRESH_SECRET', nodeEnv),
    jwtAccessTtlSeconds: parsePositiveInt(env.JWT_ACCESS_TTL_SECONDS, 900),
    jwtRefreshTtlDays: parsePositiveInt(env.JWT_REFRESH_TTL_DAYS, 30),
    otpHmacSecret: resolveRuntimeSecret(env.OTP_HMAC_SECRET, 'OTP_HMAC_SECRET', nodeEnv),
    otpTtlSeconds: parsePositiveInt(env.OTP_TTL_SECONDS, 300),
    passwordResetTtlSeconds: parsePositiveInt(env.PASSWORD_RESET_TTL_SECONDS, 900),
    mediaStorageProvider,
    mediaLocalDir: path.resolve(env.MEDIA_LOCAL_DIR?.trim() || './uploads'),
    mediaMaxFileBytes: parsePositiveInt(env.MEDIA_MAX_FILE_BYTES, 50 * 1024 * 1024),
    mediaSignedUrlTtlSeconds: parsePositiveInt(env.MEDIA_SIGNED_URL_TTL_SECONDS, 900),
    s3Bucket: env.S3_BUCKET?.trim() || '',
    s3Region: env.S3_REGION?.trim() || 'auto',
    s3Endpoint: env.S3_ENDPOINT?.trim() || '',
    s3AccessKeyId: env.S3_ACCESS_KEY_ID?.trim() || '',
    s3SecretAccessKey: env.S3_SECRET_ACCESS_KEY?.trim() || '',
    s3ForcePathStyle: env.S3_FORCE_PATH_STYLE === 'true',
    fcmProjectId: env.FCM_PROJECT_ID?.trim() || '',
    fcmServerKey: env.FCM_SERVER_KEY?.trim() || '',
    fcmAccessToken: env.FCM_ACCESS_TOKEN?.trim() || '',
    outboxPollIntervalMs: parsePositiveInt(env.OUTBOX_POLL_INTERVAL_MS, 2000),
    outboxBatchSize: parsePositiveInt(env.OUTBOX_BATCH_SIZE, 50),
    outboxMaxRetries: parsePositiveInt(env.OUTBOX_MAX_RETRIES, 5),
    wsHeartbeatIntervalMs: parsePositiveInt(env.WS_HEARTBEAT_INTERVAL_MS, 25_000),
    wsClientTimeoutMs: parsePositiveInt(env.WS_CLIENT_TIMEOUT_MS, 60_000),
  };
}
