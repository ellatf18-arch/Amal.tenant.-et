import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { loadConfig } from '../config/env.js';
import { createStructuredLogger } from '../logging/logger.js';
import { PostgresDatabasePool } from '../db/pool.js';
import { runSafeMigrations } from '../db/migrator.js';

async function main(): Promise<void> {
  const includeDevSeed = process.argv.includes('--include-dev-seed');
  const migrationDatabaseUrl = process.env.MIGRATION_DATABASE_URL?.trim();
  if (!migrationDatabaseUrl) {
    throw new Error(
      'MIGRATION_DATABASE_URL is required for schema changes. Do not run migrations with the application runtime DATABASE_URL.',
    );
  }

  const config = loadConfig({
    ...process.env,
    DATABASE_URL: migrationDatabaseUrl,
    DB_REQUIRED: 'true',
  });
  const logger = createStructuredLogger(config.logLevel);
  const db = new PostgresDatabasePool(config.database, logger, undefined, 'migration');

  const currentDir = path.dirname(fileURLToPath(import.meta.url));
  const migrationsDir = path.resolve(currentDir, '../../db/migrations');

  try {
    const result = await runSafeMigrations(db, logger, {
      migrationsDir,
      nodeEnv: config.nodeEnv,
      includeDevSeed,
    });
    logger.info('migrations_completed', {
      appliedCount: result.applied.length,
      alreadyAppliedCount: result.alreadyApplied.length,
      skippedDevSeedCount: result.skippedDevSeed.length,
    });
  } finally {
    await db.close();
  }
}

main().catch((err) => {
  console.error(
    JSON.stringify({
      timestamp: new Date().toISOString(),
      level: 'error',
      service: 'amal-migrator',
      message: err instanceof Error ? err.message : 'Migration failed',
    }),
  );
  process.exitCode = 1;
});
