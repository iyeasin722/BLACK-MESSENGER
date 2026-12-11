import { loadConfig } from '../config/env';
import { PostgresDatabase } from './pool';
import { MigrationRunner } from './migrator';

async function main(): Promise<void> {
  const command = process.argv[2] ?? 'up';
  const config = loadConfig();
  const db = new PostgresDatabase(config);
  const runner = new MigrationRunner(db);

  try {
    if (command === 'up') {
      const applied = await runner.up();
      console.log('Migrations applied:', applied.length > 0 ? applied.join(', ') : 'none (up to date)');
    } else if (command === 'down') {
      const steps = Number.parseInt(process.argv[3] ?? '1', 10) || 1;
      const rolledBack = await runner.down(steps);
      console.log('Migrations rolled back:', rolledBack.length > 0 ? rolledBack.join(', ') : 'none');
    } else if (command === 'status') {
      const rows = await runner.status();
      console.table(rows);
    } else {
      throw new Error(`Unknown migration command: ${command}`);
    }
  } finally {
    await db.close();
  }
}

main().catch((error) => {
  console.error('Migration failed:', error);
  process.exit(1);
});
