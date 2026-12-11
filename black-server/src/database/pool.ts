import { Pool, QueryResultRow } from 'pg';
import { Logger } from 'pino';
import { AppConfig } from '../config/env';

export interface QueryResultLike<T extends QueryResultRow = Record<string, unknown>> {
  rows: T[];
  rowCount: number | null;
}

export interface DbClient {
  query<T extends QueryResultRow = Record<string, unknown>>(
    text: string,
    params?: readonly unknown[],
  ): Promise<QueryResultLike<T>>;
}

export interface Database extends DbClient {
  withTransaction<T>(fn: (client: DbClient) => Promise<T>): Promise<T>;
  healthCheck(): Promise<boolean>;
  close(): Promise<void>;
}

export function buildPgPoolSslConfig(
  config: Pick<AppConfig, 'nodeEnv' | 'pgSsl' | 'pgSslRejectUnauthorized'>,
): { rejectUnauthorized: boolean } | undefined {
  if (!config.pgSsl) {
    return undefined;
  }
  const rejectUnauthorized =
    config.nodeEnv === 'production' ? true : config.pgSslRejectUnauthorized;
  return { rejectUnauthorized };
}

export class PostgresDatabase implements Database {
  private readonly pool: Pool;

  constructor(config: AppConfig, private readonly logger?: Logger) {
    this.pool = new Pool({
      connectionString: config.databaseUrl,
      max: config.pgPoolMax,
      idleTimeoutMillis: config.pgIdleTimeoutMs,
      connectionTimeoutMillis: config.pgConnectionTimeoutMs,
      ssl: buildPgPoolSslConfig(config),
    });

    this.pool.on('error', (err) => {
      if (this.logger) {
        this.logger.error({ err }, 'Unexpected PostgreSQL idle pool client error');
      } else {
        console.error('Unexpected PostgreSQL idle pool client error:', err.message);
      }
    });
  }

  async query<T extends QueryResultRow = Record<string, unknown>>(
    text: string,
    params?: readonly unknown[],
  ): Promise<QueryResultLike<T>> {
    const res =
      params && params.length > 0
        ? await this.pool.query<T>(text, params as unknown[])
        : await this.pool.query<T>(text);
    return { rows: res.rows, rowCount: res.rowCount };
  }

  async withTransaction<T>(fn: (client: DbClient) => Promise<T>): Promise<T> {
    const client = await this.pool.connect();
    try {
      await client.query('BEGIN');
      const wrapped: DbClient = {
        query: async <R extends QueryResultRow = Record<string, unknown>>(
          text: string,
          params?: readonly unknown[],
        ) => {
          const res =
            params && params.length > 0
              ? await client.query<R>(text, params as unknown[])
              : await client.query<R>(text);
          return { rows: res.rows, rowCount: res.rowCount };
        },
      };
      const result = await fn(wrapped);
      await client.query('COMMIT');
      return result;
    } catch (error) {
      try {
        await client.query('ROLLBACK');
      } catch {
        // Ignore rollback failure when connection already closed
      }
      throw error;
    } finally {
      client.release();
    }
  }

  async healthCheck(): Promise<boolean> {
    const result = await this.pool.query<{ ok: number }>('SELECT 1 AS ok');
    return result.rows[0]?.ok === 1;
  }

  async close(): Promise<void> {
    await this.pool.end();
  }
}
