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
     * Binds database identity to a verified server-side authentication principal and enforces
     * server-side membership / platform admin verification to prevent identity/tenant spoofing.
     */
    async withTenantTransaction(principal, fn, businessId = null) {
        if (!principal || typeof principal.userId !== 'string') {
            throw new ServiceUnavailableError('Valid AuthenticatedPrincipal is required for tenant transactions');
        }
        const userId = principal.userId;
        const claimedIsAdmin = principal.isPlatformAdmin === true;
        if (!UUID_REGEX.test(userId)) {
            throw new ServiceUnavailableError('Invalid user UUID context for tenant transaction');
        }
        if (businessId !== null && !UUID_REGEX.test(businessId)) {
            throw new ServiceUnavailableError('Invalid business UUID context for tenant transaction');
        }
        return this.withTransaction(async (client) => {
            // Query database user record to verify true db-backed identity and admin status
            const userRes = await client.query('SELECT id, is_platform_admin FROM public.users WHERE id = $1', [userId]);
            if (userRes.rowCount === 0) {
                throw new Error('Unauthorized identity: user principal does not exist in database');
            }
            const dbIsAdmin = userRes.rows[0]?.['is_platform_admin'] === true;
            // Prevent forged platform admin claims
            if (claimedIsAdmin && !dbIsAdmin) {
                throw new Error('Identity spoofing detected: principal claims platform admin status but database record is false');
            }
            // If a businessId is requested, enforce server-side active membership or platform admin verification
            if (businessId !== null) {
                if (!dbIsAdmin) {
                    const membershipRes = await client.query('SELECT 1 FROM public.memberships WHERE user_id = $1 AND business_id = $2 AND status = $3', [userId, businessId, 'ACTIVE']);
                    if (membershipRes.rowCount === 0) {
                        throw new Error('Unauthorized tenant context: user is not an active member of the requested business');
                    }
                }
            }
            await client.query("SELECT set_config('app.current_user_id', $1, true)", [userId]);
            await client.query("SELECT set_config('app.current_business_id', $1, true)", [businessId ?? '']);
            return fn(client);
        });
    }
    /**
     * Inspects the active PostgreSQL connection role and runtime GUC context.
     */
    async getRuntimeSecurityContext() {
        const res = await this.query('SELECT current_user::TEXT AS db_current_user, session_user::TEXT AS db_session_user, NULLIF(current_setting(\'app.current_user_id\', true), \'\')::TEXT AS app_user_id, NULLIF(current_setting(\'app.current_business_id\', true), \'\')::TEXT AS app_business_id');
        const row = res.rows[0];
        return {
            currentUser: row?.db_current_user ?? 'unknown',
            sessionUser: row?.db_session_user ?? 'unknown',
            appUserId: row?.app_user_id ?? null,
            appBusinessId: row?.app_business_id ?? null,
        };
    }
    async close() {
        if (this.pool) {
            await this.pool.end();
        }
    }
}
//# sourceMappingURL=pool.js.map