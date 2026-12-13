import crypto from 'node:crypto';
import fs from 'node:fs/promises';
import path from 'node:path';
const MIGRATION_NAME_REGEX = /^(\d{3})_([a-z0-9_]+)\.sql$/i;
export async function loadMigrationFiles(migrationsDir) {
    const entries = await fs.readdir(migrationsDir, { withFileTypes: true });
    const files = [];
    for (const entry of entries) {
        if (!entry.isFile() || !entry.name.endsWith('.sql'))
            continue;
        const match = MIGRATION_NAME_REGEX.exec(entry.name);
        if (!match || !match[1]) {
            throw new Error(`Invalid migration filename "${entry.name}". Expected NNN_description.sql`);
        }
        const version = match[1];
        const fullPath = path.resolve(migrationsDir, entry.name);
        if (!fullPath.startsWith(path.resolve(migrationsDir) + path.sep)) {
            throw new Error(`Migration path escaped directory bounds: ${entry.name}`);
        }
        const sql = await fs.readFile(fullPath, 'utf8');
        const checksumSha256 = crypto.createHash('sha256').update(sql, 'utf8').digest('hex');
        const isDevSeed = entry.name.toLowerCase().includes('seed_dev');
        files.push({
            version,
            filename: entry.name,
            fullPath,
            sql,
            checksumSha256,
            isDevSeed,
        });
    }
    return files.sort((a, b) => a.version.localeCompare(b.version));
}
export async function runSafeMigrations(db, logger, options) {
    if (options.nodeEnv === 'production' && options.includeDevSeed) {
        throw new Error('Refusing to run development seed migrations in production environment');
    }
    const files = await loadMigrationFiles(options.migrationsDir);
    await db.withTransaction(async (client) => {
        await client.query(`
      CREATE TABLE IF NOT EXISTS public.schema_migrations (
        version TEXT PRIMARY KEY,
        filename TEXT NOT NULL,
        checksum_sha256 TEXT NOT NULL,
        applied_at TIMESTAMPTZ NOT NULL DEFAULT now()
      )
    `);
    });
    const existingResult = await db.query('SELECT version, filename, checksum_sha256 FROM public.schema_migrations ORDER BY version ASC');
    const appliedMap = new Map();
    for (const row of existingResult.rows) {
        appliedMap.set(row.version, row);
    }
    const summary = {
        applied: [],
        skippedDevSeed: [],
        alreadyApplied: [],
    };
    for (const file of files) {
        if (file.isDevSeed && (options.nodeEnv === 'production' || !options.includeDevSeed)) {
            summary.skippedDevSeed.push(file.filename);
            continue;
        }
        const existing = appliedMap.get(file.version);
        if (existing) {
            if (existing.checksum_sha256 !== file.checksumSha256) {
                throw new Error(`Migration checksum mismatch for ${file.filename} (version ${file.version}). Refusing destructive reset.`);
            }
            summary.alreadyApplied.push(file.filename);
            continue;
        }
        await db.withTransaction(async (client) => {
            await client.query(file.sql);
            await client.query(`INSERT INTO public.schema_migrations (version, filename, checksum_sha256)
         VALUES ($1, $2, $3)`, [file.version, file.filename, file.checksumSha256]);
        });
        logger.info('migration_applied', {
            version: file.version,
            filename: file.filename,
        });
        summary.applied.push(file.filename);
    }
    return summary;
}
//# sourceMappingURL=migrator.js.map