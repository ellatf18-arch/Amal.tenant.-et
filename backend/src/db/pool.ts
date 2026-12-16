import { Pool, type PoolClient, type PoolConfig, type QueryResult, type QueryResultRow } from 'pg';
import type { AppConfig } from '../config/env.js';
import { ServiceUnavailableError } from '../errors/appError.js';
import { sanitizeLogText, type StructuredLogger } from '../logging/logger.js';
import type { AuthenticatedPrincipal } from '../security/authContext.js';

export interface DatabaseHealthStatus {
  status: 'not_configured' | 'connected' | 'unreachable';
  configured: boolean;
  required: boolean;
  latencyMs: number | null;
  detail: string;
}

export interface DatabaseClient {
  query<T extends QueryResultRow = QueryResultRow>(
    text: string,
    params?: ReadonlyArray<unknown>,
  ): Promise<QueryResult<T>>;
}

export interface DatabasePool {
  isConfigured(): boolean;
  checkHealth(): Promise<DatabaseHealthStatus>;
  query<T extends QueryResultRow = QueryResultRow>(
    text: string,
    params?: ReadonlyArray<unknown>,
  ): Promise<QueryResult<T>>;
  withTransaction<T>(fn: (client: DatabaseClient) => Promise<T>): Promise<T>;
  withUserTransaction<T>(userId: string, fn: (client: DatabaseClient) => Promise<T>): Promise<T>;
  withNewUserTransaction<T>(userId: string, fn: (client: DatabaseClient) => Promise<T>): Promise<T>;
  withTenantTransaction<T>(
    principal: AuthenticatedPrincipal,
    fn: (client: DatabaseClient) => Promise<T>,
    businessId?: string | null,
  ): Promise<T>;
  close(): Promise<void>;
}

export interface PgPoolLike {
  query<T extends QueryResultRow = QueryResultRow>(
    text: string,
    params?: unknown[],
  ): Promise<QueryResult<T>>;
  connect(): Promise<
    Pick<PoolClient, 'query' | 'release'>
  >;
  end(): Promise<void>;
}

const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

export function buildPgPoolConfig(dbConfig: AppConfig['database']): PoolConfig {
  if (!dbConfig.url) {
    throw new ServiceUnavailableError('Database connection string is not configured');
  }

  const ssl =
    dbConfig.sslMode === 'disable'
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

export class PostgresDatabasePool implements DatabasePool {
  private readonly pool: PgPoolLike | null;
  private readonly required: boolean;
  private readonly logger: StructuredLogger;
  private readonly connectionMode: 'runtime' | 'migration';

  constructor(
    dbConfig: AppConfig['database'],
    logger: StructuredLogger,
    injectedPool?: PgPoolLike | null,
    connectionMode: 'runtime' | 'migration' = 'runtime',
  ) {
    this.required = dbConfig.required;
    this.logger = logger;
    this.connectionMode = connectionMode;
    if (injectedPool !== undefined) {
      this.pool = injectedPool;
    } else if (dbConfig.url) {
      const pgPool = new Pool(buildPgPoolConfig(dbConfig));
      pgPool.on('error', (err) => {
        this.logger.error('pg_pool_idle_client_error', {
          message: sanitizeLogText(err.message),
        });
      });
      this.pool = pgPool;
    } else {
      this.pool = null;
    }
  }

  isConfigured(): boolean {
    return this.pool !== null;
  }

  async checkHealth(): Promise<DatabaseHealthStatus> {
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
      const roleResult = await this.pool.query<{
        current_role_is_superuser: boolean;
        current_role_bypasses_rls: boolean;
        current_role_can_create_database: boolean;
        current_role_can_create_role: boolean;
        current_role_can_replicate: boolean;
        session_role_is_superuser: boolean;
        session_role_bypasses_rls: boolean;
        session_role_can_create_database: boolean;
        session_role_can_create_role: boolean;
        session_role_can_replicate: boolean;
        session_role_has_privileged_membership: boolean;
      }>(`
        SELECT
          current_role_meta.rolsuper AS current_role_is_superuser,
          current_role_meta.rolbypassrls AS current_role_bypasses_rls,
          current_role_meta.rolcreatedb AS current_role_can_create_database,
          current_role_meta.rolcreaterole AS current_role_can_create_role,
          current_role_meta.rolreplication AS current_role_can_replicate,
          session_role_meta.rolsuper AS session_role_is_superuser,
          session_role_meta.rolbypassrls AS session_role_bypasses_rls,
          session_role_meta.rolcreatedb AS session_role_can_create_database,
          session_role_meta.rolcreaterole AS session_role_can_create_role,
          session_role_meta.rolreplication AS session_role_can_replicate,
          EXISTS (
            SELECT 1
            FROM pg_catalog.pg_roles AS elevated_role
            WHERE (
              elevated_role.rolsuper
              OR elevated_role.rolbypassrls
              OR elevated_role.rolcreatedb
              OR elevated_role.rolcreaterole
              OR elevated_role.rolreplication
            )
            AND pg_catalog.pg_has_role(session_role_meta.rolname, elevated_role.oid, 'MEMBER')
          ) AS session_role_has_privileged_membership
        FROM pg_catalog.pg_roles AS current_role_meta
        JOIN pg_catalog.pg_roles AS session_role_meta
          ON session_role_meta.rolname = session_user
        WHERE current_role_meta.rolname = current_user
      `);
      const role = roleResult.rows[0];
      const unsafeRole =
        !role ||
        role.current_role_is_superuser ||
        role.current_role_bypasses_rls ||
        role.current_role_can_create_database ||
        role.current_role_can_create_role ||
        role.current_role_can_replicate ||
        role.session_role_is_superuser ||
        role.session_role_bypasses_rls ||
        role.session_role_can_create_database ||
        role.session_role_can_create_role ||
        role.session_role_can_replicate ||
        role.session_role_has_privileged_membership;

      if (unsafeRole) {
        return {
          status: 'unreachable',
          configured: true,
          required: this.required,
          latencyMs: Math.round((performance.now() - start) * 100) / 100,
          detail: 'PostgreSQL connection role is privileged or does not enforce row-level security',
        };
      }

      return {
        status: 'connected',
        configured: true,
        required: this.required,
        latencyMs: Math.round((performance.now() - start) * 100) / 100,
        detail: 'PostgreSQL connection healthy with tenant-safe role',
      };
    } catch (err) {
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

  private async assertSafeRuntimeRole(client: Pick<PoolClient, 'query'>): Promise<void> {
    const roleRes = await client.query<{
      current_user_name: string;
      session_user_name: string;
      current_role_is_superuser: boolean;
      current_role_bypasses_rls: boolean;
      current_role_can_create_database: boolean;
      current_role_can_create_role: boolean;
      current_role_can_replicate: boolean;
      session_role_is_superuser: boolean;
      session_role_bypasses_rls: boolean;
      session_role_can_create_database: boolean;
      session_role_can_create_role: boolean;
      session_role_can_replicate: boolean;
      session_role_has_privileged_membership: boolean;
    }>(`
      SELECT
        current_user::TEXT AS current_user_name,
        session_user::TEXT AS session_user_name,
        current_role_meta.rolsuper AS current_role_is_superuser,
        current_role_meta.rolbypassrls AS current_role_bypasses_rls,
        current_role_meta.rolcreatedb AS current_role_can_create_database,
        current_role_meta.rolcreaterole AS current_role_can_create_role,
        current_role_meta.rolreplication AS current_role_can_replicate,
        session_role_meta.rolsuper AS session_role_is_superuser,
        session_role_meta.rolbypassrls AS session_role_bypasses_rls,
        session_role_meta.rolcreatedb AS session_role_can_create_database,
        session_role_meta.rolcreaterole AS session_role_can_create_role,
        session_role_meta.rolreplication AS session_role_can_replicate,
        EXISTS (
          SELECT 1
          FROM pg_catalog.pg_roles AS elevated_role
          WHERE (
            elevated_role.rolsuper
            OR elevated_role.rolbypassrls
            OR elevated_role.rolcreatedb
            OR elevated_role.rolcreaterole
            OR elevated_role.rolreplication
          )
          AND pg_catalog.pg_has_role(session_role_meta.rolname, elevated_role.oid, 'MEMBER')
        ) AS session_role_has_privileged_membership
      FROM pg_catalog.pg_roles AS current_role_meta
      JOIN pg_catalog.pg_roles AS session_role_meta
        ON session_role_meta.rolname = session_user
      WHERE current_role_meta.rolname = current_user
    `);
    const role = roleRes.rows[0];
    const unsafeRole =
      !role ||
      role.current_user_name !== role.session_user_name ||
      role.session_role_has_privileged_membership ||
      role.current_role_is_superuser ||
      role.current_role_bypasses_rls ||
      role.current_role_can_create_database ||
      role.current_role_can_create_role ||
      role.current_role_can_replicate ||
      role.session_role_is_superuser ||
      role.session_role_bypasses_rls ||
      role.session_role_can_create_database ||
      role.session_role_can_create_role ||
      role.session_role_can_replicate;

    if (unsafeRole) {
      this.logger.error('unsafe_database_runtime_role', {
        currentUser: role?.current_user_name ?? 'unknown',
        sessionUser: role?.session_user_name ?? 'unknown',
      });
      throw new ServiceUnavailableError(
        'Application database access requires a dedicated non-privileged login role with RLS enforcement; privileged owner or BYPASSRLS connections are refused',
      );
    }
  }

  async query<T extends QueryResultRow = QueryResultRow>(
    text: string,
    params: ReadonlyArray<unknown> = [],
  ): Promise<QueryResult<T>> {
    if (!this.pool) {
      throw new ServiceUnavailableError('Database connection is not configured');
    }

    let client: Pick<PoolClient, 'query' | 'release'> | null = null;
    try {
      client = await this.pool.connect();
      if (this.connectionMode === 'runtime') {
        await this.assertSafeRuntimeRole(client);
      }
      return await client.query<T>(text, [...params]);
    } catch (err) {
      const safeMsg = err instanceof Error ? sanitizeLogText(err.message) : 'Query error';
      this.logger.error('database_query_failed', { reason: safeMsg });
      if (err instanceof ServiceUnavailableError) throw err;
      throw new ServiceUnavailableError('Database operation unavailable');
    } finally {
      if (client) client.release();
    }
  }

  async withTransaction<T>(fn: (client: DatabaseClient) => Promise<T>): Promise<T> {
    if (!this.pool) {
      throw new ServiceUnavailableError('Database connection is not configured');
    }

    let client: Pick<PoolClient, 'query' | 'release'>;
    try {
      client = await this.pool.connect();
    } catch (err) {
      const safeMsg = err instanceof Error ? sanitizeLogText(err.message) : 'Connect error';
      this.logger.error('database_connect_failed', { reason: safeMsg });
      throw new ServiceUnavailableError('Could not acquire database connection');
    }

    let releaseErr = false;
    try {
      if (this.connectionMode === 'runtime') {
        await this.assertSafeRuntimeRole(client);
      }
      await client.query('BEGIN');
      const wrappedClient: DatabaseClient = {
        query: <R extends QueryResultRow = QueryResultRow>(
          text: string,
          params: ReadonlyArray<unknown> = [],
        ) => client.query<R>(text, [...params]),
      };
      const result = await fn(wrappedClient);
      await client.query('COMMIT');
      return result;
    } catch (err) {
      releaseErr = true;
      try {
        await client.query('ROLLBACK');
      } catch {
        // Ignore rollback failure on broken socket; client will be destroyed via release(true).
      }
      throw err;
    } finally {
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
  private async withRlsIdentityTransaction<T>(
    userId: string,
    businessId: string | null,
    requireExistingUser: boolean,
    fn: (client: DatabaseClient) => Promise<T>,
  ): Promise<T> {
    if (!UUID_REGEX.test(userId)) {
      throw new ServiceUnavailableError('Invalid user UUID context for tenant transaction');
    }
    if (businessId !== null && !UUID_REGEX.test(businessId)) {
      throw new ServiceUnavailableError('Invalid business UUID context for tenant transaction');
    }

    return this.withTransaction(async (client) => {
      // These values are server-derived and transaction-local. Establish them
      // before any query against RLS-protected identity or tenant tables.
      await client.query("SELECT set_config('app.current_user_id', $1, true)", [userId]);
      await client.query("SELECT set_config('app.current_business_id', $1, true)", [businessId ?? '']);

      if (requireExistingUser) {
        const userRes = await client.query(
          'SELECT id FROM public.users WHERE id = $1 AND deleted_at IS NULL',
          [userId],
        );
        if (userRes.rowCount === 0) {
          throw new Error('Unauthorized identity: user principal does not exist in database');
        }
      }

      return fn(client);
    });
  }

  async withUserTransaction<T>(
    userId: string,
    fn: (client: DatabaseClient) => Promise<T>,
  ): Promise<T> {
    return this.withRlsIdentityTransaction(userId, null, true, fn);
  }

  async withNewUserTransaction<T>(
    userId: string,
    fn: (client: DatabaseClient) => Promise<T>,
  ): Promise<T> {
    // Caller must generate this UUID server-side; the users_self_insert RLS
    // policy requires the inserted row ID to equal this transaction identity.
    return this.withRlsIdentityTransaction(userId, null, false, fn);
  }

  async withTenantTransaction<T>(
    principal: AuthenticatedPrincipal,
    fn: (client: DatabaseClient) => Promise<T>,
    businessId: string | null = null,
  ): Promise<T> {
    if (!principal || typeof principal.userId !== 'string') {
      throw new ServiceUnavailableError('Valid AuthenticatedPrincipal is required for tenant transactions');
    }
    const userId = principal.userId;
    const claimedIsAdmin = principal.isPlatformAdmin === true;

    return this.withRlsIdentityTransaction(userId, businessId, true, async (client) => {
      const userRes = await client.query(
        'SELECT id, is_platform_admin FROM public.users WHERE id = $1 AND deleted_at IS NULL',
        [userId],
      );
      const dbIsAdmin = userRes.rows[0]?.['is_platform_admin'] === true;

      // Require the validated token principal and live database record to agree.
      if (claimedIsAdmin !== dbIsAdmin) {
        throw new Error('Authentication principal platform-admin status does not match the active database record');
      }

      // RLS identity is already established; this lookup is now tenant-scoped.
      if (businessId !== null && !dbIsAdmin) {
        const membershipRes = await client.query(
          'SELECT 1 FROM public.memberships WHERE user_id = $1 AND business_id = $2 AND status = $3',
          [userId, businessId, 'ACTIVE'],
        );
        if (membershipRes.rowCount === 0) {
          throw new Error('Unauthorized tenant context: user is not an active member of the requested business');
        }
      }

      return fn(client);
    });
  }

  /**
   * Inspects the active PostgreSQL connection role and runtime GUC context.
   */
  async getRuntimeSecurityContext(): Promise<{
    currentUser: string;
    sessionUser: string;
    appUserId: string | null;
    appBusinessId: string | null;
  }> {
    const res = await this.query<{
      db_current_user: string;
      db_session_user: string;
      app_user_id: string | null;
      app_business_id: string | null;
    }>('SELECT current_user::TEXT AS db_current_user, session_user::TEXT AS db_session_user, NULLIF(current_setting(\'app.current_user_id\', true), \'\')::TEXT AS app_user_id, NULLIF(current_setting(\'app.current_business_id\', true), \'\')::TEXT AS app_business_id');

    const row = res.rows[0];
    return {
      currentUser: row?.db_current_user ?? 'unknown',
      sessionUser: row?.db_session_user ?? 'unknown',
      appUserId: row?.app_user_id ?? null,
      appBusinessId: row?.app_business_id ?? null,
    };
  }

  async close(): Promise<void> {
    if (this.pool) {
      await this.pool.end();
    }
  }
}
