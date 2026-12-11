import fs from 'node:fs/promises';
import path from 'node:path';
import { Database } from './pool';

export interface MigrationRecord {
  version: string;
  name: string;
  applied_at: string;
}

export class MigrationRunner {
  constructor(
    private readonly db: Database,
    private readonly migrationsDir: string = path.resolve(__dirname, '../../migrations'),
  ) {}

  async ensureMigrationsTable(): Promise<void> {
    const existsRes = await this.db.query<{ exists: boolean }>(
      `SELECT EXISTS (
         SELECT 1 FROM information_schema.tables
         WHERE table_schema = 'public' AND table_name = 'schema_migrations'
       ) AS exists`,
    );
    if (existsRes.rows[0]?.exists) {
      return;
    }
    await this.db.query(`
      CREATE TABLE schema_migrations (
        version VARCHAR(64) PRIMARY KEY,
        name VARCHAR(255) NOT NULL,
        applied_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
      )
    `);
  }

  private async listMigrationFiles(direction: 'up' | 'down'): Promise<Array<{ version: string; name: string; filePath: string }>> {
    const entries = await fs.readdir(this.migrationsDir);
    const suffix = `.${direction}.sql`;
    return entries
      .filter((entry) => entry.endsWith(suffix))
      .sort((a, b) => (direction === 'up' ? a.localeCompare(b) : b.localeCompare(a)))
      .map((entry) => {
        const base = entry.slice(0, -suffix.length);
        const [version = base] = base.split('_');
        return {
          version,
          name: base,
          filePath: path.join(this.migrationsDir, entry),
        };
      });
  }

  async up(): Promise<string[]> {
    await this.ensureMigrationsTable();
    const appliedRes = await this.db.query<{ version: string }>('SELECT version FROM schema_migrations');
    const applied = new Set(appliedRes.rows.map((r) => r.version));
    const files = await this.listMigrationFiles('up');
    const executed: string[] = [];

    for (const file of files) {
      if (applied.has(file.version)) {
        continue;
      }
      const sql = await fs.readFile(file.filePath, 'utf8');
      await this.db.withTransaction(async (tx) => {
        await tx.query(sql);
        await tx.query('INSERT INTO schema_migrations (version, name) VALUES ($1, $2)', [
          file.version,
          file.name,
        ]);
      });
      executed.push(file.name);
    }

    return executed;
  }

  async down(steps = 1): Promise<string[]> {
    await this.ensureMigrationsTable();
    const appliedRes = await this.db.query<{ version: string; name: string }>(
      'SELECT version, name FROM schema_migrations ORDER BY version DESC LIMIT $1',
      [steps],
    );
    const downFiles = await this.listMigrationFiles('down');
    const byVersion = new Map(downFiles.map((f) => [f.version, f]));
    const rolledBack: string[] = [];

    for (const row of appliedRes.rows) {
      const file = byVersion.get(row.version);
      if (!file) {
        throw new Error(`Missing down migration for version ${row.version}`);
      }
      const sql = await fs.readFile(file.filePath, 'utf8');
      await this.db.withTransaction(async (tx) => {
        await tx.query(sql);
        await tx.query('DELETE FROM schema_migrations WHERE version = $1', [row.version]);
      });
      rolledBack.push(row.name);
    }

    return rolledBack;
  }

  async status(): Promise<MigrationRecord[]> {
    await this.ensureMigrationsTable();
    const res = await this.db.query<MigrationRecord>(
      'SELECT version, name, applied_at FROM schema_migrations ORDER BY version ASC',
    );
    return res.rows;
  }
}
