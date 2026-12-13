import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { loadConfig } from '../config/env.js';
import { createStructuredLogger } from '../logging/logger.js';
import { PostgresDatabasePool } from '../db/pool.js';
import { runSafeMigrations } from '../db/migrator.js';
async function main() {
    const includeDevSeed = process.argv.includes('--include-dev-seed');
    const config = loadConfig({
        ...process.env,
        DB_REQUIRED: 'true',
    });
    const logger = createStructuredLogger(config.logLevel);
    const db = new PostgresDatabasePool(config.database, logger);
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
    }
    finally {
        await db.close();
    }
}
main().catch((err) => {
    console.error(JSON.stringify({
        timestamp: new Date().toISOString(),
        level: 'error',
        service: 'amal-migrator',
        message: err instanceof Error ? err.message : 'Migration failed',
    }));
    process.exitCode = 1;
});
//# sourceMappingURL=migrate.js.map