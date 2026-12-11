import path from 'node:path';
import { describe, expect, it, vi } from 'vitest';
import { loadConfig } from '../src/config/env';
import { MigrationRunner } from '../src/database/migrator';
import { buildPgPoolSslConfig, PostgresDatabase } from '../src/database/pool';
import { PgMemDatabase } from './helpers/testHarness';

const EXPECTED_TABLES = [
  'users',
  'user_profiles',
  'user_devices',
  'user_sessions',
  'refresh_tokens',
  'otp_verifications',
  'conversations',
  'conversation_members',
  'messages',
  'message_attachments',
  'message_reactions',
  'message_receipts',
  'groups',
  'group_members',
  'channels',
  'channel_members',
  'notifications',
  'blocked_users',
  'reported_users',
  'outbox_events',
  'media_files',
  'media_upload_chunks',
];

describe('PostgreSQL Migrations', () => {
  it('applies all up migrations, verifies all required tables, rolls back, and re-applies cleanly', async () => {
    const db = new PgMemDatabase();
    const migrator = new MigrationRunner(db, path.resolve(process.cwd(), 'migrations'));

    const applied = await migrator.up();
    expect(applied).toEqual([
      '001_auth_and_users',
      '002_messaging_groups_channels',
      '003_media_notifications_outbox',
    ]);

    // Idempotent second run should apply nothing
    const secondRun = await migrator.up();
    expect(secondRun).toEqual([]);

    const tablesRes = await db.query<{ table_name: string }>(
      "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
    );
    const tableSet = new Set(tablesRes.rows.map((r) => r.table_name));
    for (const table of EXPECTED_TABLES) {
      expect(tableSet.has(table)).toBe(true);
    }

    // Rollback latest migration (003) and verify rollback tracking + table removal
    const rolledBackOne = await migrator.down(1);
    expect(rolledBackOne).toEqual(['003_media_notifications_outbox']);
    const afterDown = await migrator.status();
    expect(afterDown.map((r) => r.version)).toEqual(['001', '002']);

    const afterDownTables = await db.query<{ table_name: string }>(
      "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
    );
    const afterDownSet = new Set(afterDownTables.rows.map((r) => r.table_name));
    expect(afterDownSet.has('outbox_events')).toBe(false);
    expect(afterDownSet.has('users')).toBe(true);

    // Rollback remaining 2 migrations and confirm all user tables dropped
    const rolledBackRest = await migrator.down(2);
    expect(rolledBackRest).toEqual(['002_messaging_groups_channels', '001_auth_and_users']);

    const finalTables = await db.query<{ table_name: string }>(
      "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
    );
    const finalSet = new Set(finalTables.rows.map((r) => r.table_name));
    expect(finalSet.has('users')).toBe(false);
    expect(finalSet.has('messages')).toBe(false);

    await db.close();

    // Verify default portable MigrationRunner path resolves migrations without process.cwd()
    const freshDb = new PgMemDatabase();
    const freshMigrator = new MigrationRunner(freshDb);
    const reapplied = await freshMigrator.up();
    expect(reapplied).toEqual([
      '001_auth_and_users',
      '002_messaging_groups_channels',
      '003_media_notifications_outbox',
    ]);
    await freshDb.close();
  });

  it('enforces safe PostgreSQL SSL/TLS configuration and prevents disabling verification in production', () => {
    const devNoSsl = loadConfig({ NODE_ENV: 'development', PG_SSL: 'false' });
    expect(buildPgPoolSslConfig(devNoSsl)).toBeUndefined();

    const devSslDefault = loadConfig({ NODE_ENV: 'development', PG_SSL: 'true' });
    expect(buildPgPoolSslConfig(devSslDefault)).toEqual({ rejectUnauthorized: true });

    const devSslSelfSigned = loadConfig({
      NODE_ENV: 'development',
      PG_SSL: 'true',
      PG_SSL_REJECT_UNAUTHORIZED: 'false',
    });
    expect(buildPgPoolSslConfig(devSslSelfSigned)).toEqual({ rejectUnauthorized: false });

    expect(() =>
      loadConfig({
        NODE_ENV: 'production',
        JWT_ACCESS_SECRET: 'a'.repeat(32),
        JWT_REFRESH_SECRET: 'b'.repeat(32),
        OTP_HMAC_SECRET: 'c'.repeat(32),
        PG_SSL: 'true',
        PG_SSL_REJECT_UNAUTHORIZED: 'false',
      }),
    ).toThrow(/PG_SSL_REJECT_UNAUTHORIZED cannot be disabled in production/);

    const prodSsl = loadConfig({
      NODE_ENV: 'production',
      JWT_ACCESS_SECRET: 'a'.repeat(32),
      JWT_REFRESH_SECRET: 'b'.repeat(32),
      OTP_HMAC_SECRET: 'c'.repeat(32),
      PG_SSL: 'true',
    });
    expect(buildPgPoolSslConfig(prodSsl)).toEqual({ rejectUnauthorized: true });
  });

  it('uses simple query without empty params array for multi-statement SQL and attaches pool error listener', async () => {
    const cfg = loadConfig({ NODE_ENV: 'test', LOG_LEVEL: 'silent' });
    const db = new PostgresDatabase(cfg);
    const internalPool = (db as unknown as { pool: { query: (...args: unknown[]) => Promise<unknown>; connect: () => Promise<unknown>; emit: (ev: string, err: Error) => boolean } }).pool;

    const poolQuerySpy = vi
      .spyOn(internalPool, 'query')
      .mockResolvedValue({ rows: [{ ok: 1 }], rowCount: 1 });

    await db.query('CREATE TABLE a (id INT); CREATE TABLE b (id INT);');
    expect(poolQuerySpy).toHaveBeenLastCalledWith('CREATE TABLE a (id INT); CREATE TABLE b (id INT);');

    await db.query('SELECT 1;', []);
    expect(poolQuerySpy).toHaveBeenLastCalledWith('SELECT 1;');

    await db.query('SELECT $1::int', [42]);
    expect(poolQuerySpy).toHaveBeenLastCalledWith('SELECT $1::int', [42]);

    const mockClient = {
      query: vi.fn().mockResolvedValue({ rows: [], rowCount: 0 }),
      release: vi.fn(),
    };
    vi.spyOn(internalPool, 'connect').mockResolvedValue(mockClient);

    await db.withTransaction(async (tx) => {
      await tx.query('SELECT 1; SELECT 2;');
      await tx.query('SELECT $1::text', ['ok']);
    });

    expect(mockClient.query).toHaveBeenNthCalledWith(1, 'BEGIN');
    expect(mockClient.query).toHaveBeenNthCalledWith(2, 'SELECT 1; SELECT 2;');
    expect(mockClient.query).toHaveBeenNthCalledWith(3, 'SELECT $1::text', ['ok']);
    expect(mockClient.query).toHaveBeenNthCalledWith(4, 'COMMIT');
    expect(mockClient.release).toHaveBeenCalledTimes(1);

    // Ensure idle pool errors are caught cleanly by the listener instead of throwing uncaughtException
    const errorSpy = vi.spyOn(console, 'error').mockImplementation(() => {});
    expect(() => internalPool.emit('error', new Error('simulated idle disconnect'))).not.toThrow();
    expect(errorSpy).toHaveBeenCalled();
    errorSpy.mockRestore();

    await db.close();
  });
});
