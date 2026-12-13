import { Pool } from 'pg';
import { ServiceUnavailableError } from '../errors/appError.js';
import { sanitizeLogText } from '../logging/logger.js';
const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
export function buildPgPoolConfig(dbConfig) {
    if (!dbConfig.url) {
        throw new ServiceUnavailableError('Database connection string is not configured');
    }
    const ssl = dbConfig.sslMode === 'disable'
        ? false
        : dbConfig.sslMode === 'verify-full'
            ? { rejectUnauthorized: true }
            : { rejectUnauthorized: false };
    return {
        connectionString: dbConfig.url,
        max: dbConfig.poolMax,
        connectionTimeoutMillis: dbConfig.connectTimeoutMs,
        idleTimeoutMillis: 30_000,
        ssl,
        options: `-c statement_timeout=${dbConfig.statementTimeoutMs}`,
        application_name: 'amal-backend',
    };
}
export class PostgresDatabasePool {
    pool;
    required;
    logger;
    constructor(dbConfig, logger, injectedPool) {
        this.required = dbConfig.required;
        this.logger = logger;
        if (injectedPool !== undefined) {
            this.pool = injectedPool;
        }
        else if (dbConfig.url) {
            const pgPool = new Pool(buildPgPoolConfig(dbConfig));
            pgPool.on('error', (err) => {
                this.logger.error('pg_pool_idle_client_error', {
                    message: sanitizeLogText(err.message),
                });
            });
            this.pool = pgPool;
        }
        else {
            this.pool = null;
        }
    }
    isConfigured() {
        return this.pool !== null;
    }
    async checkHealth() {
        if (!this.pool) {
            return {
                status: 'not_configured',
                configured: false,
                required: this.required,
                latencyMs: null,
                detail: 'DATABASE_URL is not configured',
            };
        }
        const start = performance.now();
        try {
            await this.pool.query('SELECT 1 AS ok');
            return {
                status: 'connected',
                configured: true,
                required: this.required,
                latencyMs: Math.round((performance.now() - start) * 100) / 100,
                detail: 'PostgreSQL connection healthy',
            };
        }
        catch (err) {
            const safeMsg = err instanceof Error ? sanitizeLogText(err.message) : 'Connection failed';
            this.logger.warn('database_health_probe_failed', { reason: safeMsg });
            return {
                status: 'unreachable',
                configured: true,
                required: this.required,
                latencyMs: Math.round((performance.now() - start) * 100) / 100,
                detail: 'Database connection check failed',
            };
        }
    }
    async query(text, params = []) {
        if (!this.pool) {
            throw new ServiceUnavailableError('Database connection is not configured');
        }
        try {
            return await this.pool.query(text, [...params]);
        }
        catch (err) {
            const safeMsg = err instanceof Error ? sanitizeLogText(err.message) : 'Query error';
            this.logger.error('database_query_failed', { reason: safeMsg });
            throw new ServiceUnavailableError('Database operation unavailable');
        }
    }
    async withTransaction(fn) {
        if (!this.pool) {
            throw new ServiceUnavailableError('Database connection is not configured');
        }
        let client;
        try {
            client = await this.pool.connect();
        }
        catch (err) {
            const safeMsg = err instanceof Error ? sanitizeLogText(err.message) : 'Connect error';
            this.logger.error('database_connect_failed', { reason: safeMsg });
            throw new ServiceUnavailableError('Could not acquire database connection');
        }
        let releaseErr = false;
        try {
            await client.query('BEGIN');
            const wrappedClient = {
                query: (text, params = []) => client.query(text, [...params]),
            };
            const result = await fn(wrappedClient);
            await client.query('COMMIT');
            return result;
        }
        catch (err) {
            releaseErr = true;
            try {
                await client.query('ROLLBACK');
            }
            catch {
                // Ignore rollback failure on broken socket; client will be destroyed via release(true).
            }
            throw err;
        }
        finally {
            client.release(releaseErr);
        }
    }
    /**
     * Executes a query block inside a transaction with RLS context (`app.current_user_id`
     * and optional `app.current_business_id`) bound strictly via `SET LOCAL` + `set_config`
     * so connection poolers (e.g., Neon PgBouncer) never leak tenant state across requests.
     */
    async withTenantTransaction(userId, fn, businessId = null) {
        if (!UUID_REGEX.test(userId)) {
            throw new ServiceUnavailableError('Invalid user UUID context for tenant transaction');
        }
        if (businessId !== null && !UUID_REGEX.test(businessId)) {
            throw new ServiceUnavailableError('Invalid business UUID context for tenant transaction');
        }
        return this.withTransaction(async (client) => {
            await client.query("SELECT set_config('app.current_user_id', $1, true)", [userId]);
            await client.query("SELECT set_config('app.current_business_id', $1, true)", [businessId ?? '']);
            return fn(client);
        });
    }
    async close() {
        if (this.pool) {
            await this.pool.end();
        }
    }
}
//# sourceMappingURL=pool.js.map