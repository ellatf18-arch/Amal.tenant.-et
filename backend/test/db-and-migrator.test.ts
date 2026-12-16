import assert from 'node:assert/strict';
import path from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';
import type { QueryResult } from 'pg';
import { loadConfig } from '../src/config/env.js';
import { loadMigrationFiles, runSafeMigrations } from '../src/db/migrator.js';
import { PostgresDatabasePool, type PgPoolLike } from '../src/db/pool.js';
import { ServiceUnavailableError } from '../src/errors/appError.js';
import { createStructuredLogger } from '../src/logging/logger.js';

const silentLogger = createStructuredLogger('silent');

const safeDbRole = {
  current_user_name: 'amal_test_runtime',
  session_user_name: 'amal_test_runtime',
  current_role_is_superuser: false,
  current_role_bypasses_rls: false,
  current_role_can_create_database: false,
  current_role_can_create_role: false,
  current_role_can_replicate: false,
  session_role_is_superuser: false,
  session_role_bypasses_rls: false,
  session_role_can_create_database: false,
  session_role_can_create_role: false,
  session_role_can_replicate: false,
  session_role_has_privileged_membership: false,
};

test('PostgresDatabasePool handles unconfigured DB and transaction rollback safely', async () => {
  const cfg = loadConfig({ NODE_ENV: 'test', LOG_LEVEL: 'silent' });
  const unconfigured = new PostgresDatabasePool(cfg.database, silentLogger);

  assert.equal(unconfigured.isConfigured(), false);
  const health = await unconfigured.checkHealth();
  assert.equal(health.status, 'not_configured');
  await assert.rejects(() => unconfigured.query('SELECT 1'), ServiceUnavailableError);

  const executedQueries: Array<{ text: string; params: unknown[] | undefined }> = [];
  let releasedWithError: boolean | undefined;

  const mockPool: PgPoolLike = {
    async query<T extends Record<string, unknown>>() {
      return { rows: [], rowCount: 0 } as unknown as QueryResult<T>;
    },
    async connect() {
      return {
        async query(text: string, params?: unknown[]) {
          executedQueries.push({ text, params });
          if (text.includes('current_role_meta.rolsuper AS current_role_is_superuser')) {
            return { rows: [safeDbRole], rowCount: 1 } as unknown as QueryResult;
          }
          if (text.includes('FROM public.users')) {
            return { rows: [{ id: params?.[0] ?? '11111111-1111-4111-8111-111111111111', is_platform_admin: false }], rowCount: 1 } as unknown as QueryResult;
          }
          if (text.includes('SELECT 1 FROM public.memberships')) {
            return { rows: [{ '?column?': 1 }], rowCount: 1 } as unknown as QueryResult;
          }
          return { rows: [], rowCount: 0 } as unknown as QueryResult;
        },
        release(err?: boolean | Error) {
          releasedWithError = Boolean(err);
        },
      } as never;
    },
    async end() {},
  };

  const dbWithMock = new PostgresDatabasePool(
    { ...cfg.database, url: 'postgresql://u:p@localhost:5432/amal', sslMode: 'disable' },
    silentLogger,
    mockPool,
  );

  // Tenant transaction sets transaction-local RLS GUCs cleanly
  const principal = {
    userId: '11111111-1111-4111-8111-111111111111',
    email: 'owner@amal.et',
    isPlatformAdmin: false,
    sessionId: 'sess_test',
  };
  const validBizId = '22222222-2222-4222-8222-222222222222';
  await dbWithMock.withTenantTransaction(
    principal,
    async (client) => {
      await client.query('SELECT id FROM businesses');
    },
    validBizId,
  );

  assert.ok(executedQueries[0]?.text.includes('current_role_meta.rolsuper AS current_role_is_superuser'));
  assert.equal(executedQueries[1]?.text, 'BEGIN');
  assert.equal(executedQueries[2]?.text, "SELECT set_config('app.current_user_id', $1, true)");
  assert.deepEqual(executedQueries[2]?.params, [principal.userId]);
  assert.equal(executedQueries[3]?.text, "SELECT set_config('app.current_business_id', $1, true)");
  assert.deepEqual(executedQueries[3]?.params, [validBizId]);
  assert.equal(executedQueries[4]?.text, 'SELECT id FROM public.users WHERE id = $1 AND deleted_at IS NULL');
  assert.equal(executedQueries[5]?.text, 'SELECT id, is_platform_admin FROM public.users WHERE id = $1 AND deleted_at IS NULL');
  assert.equal(executedQueries[6]?.text, 'SELECT 1 FROM public.memberships WHERE user_id = $1 AND business_id = $2 AND status = $3');
  assert.equal(executedQueries[7]?.text, 'SELECT id FROM businesses');
  assert.equal(executedQueries[8]?.text, 'COMMIT');
  assert.equal(releasedWithError, false);

  // Error inside transaction triggers ROLLBACK
  executedQueries.length = 0;
  await assert.rejects(
    () =>
      dbWithMock.withTransaction(async () => {
        throw new Error('simulated failure');
      }),
    /simulated failure/,
  );
  assert.ok(executedQueries[0]?.text.includes('current_role_meta.rolsuper AS current_role_is_superuser'));
  assert.equal(executedQueries[1]?.text, 'BEGIN');
  assert.equal(executedQueries[2]?.text, 'ROLLBACK');
  assert.equal(releasedWithError, true);
});

test('runtime pool rejects inherited privileged memberships and role switching', async () => {
  const cfg = loadConfig({ NODE_ENV: 'test', LOG_LEVEL: 'silent' });
  for (const roleOverride of [
    { session_role_has_privileged_membership: true },
    { current_user_name: 'amal_escalated_role' },
  ]) {
    const executed: string[] = [];
    const role = { ...safeDbRole, ...roleOverride };
    const mockPool: PgPoolLike = {
      async query<T extends Record<string, unknown>>() {
        return { rows: [], rowCount: 0 } as unknown as QueryResult<T>;
      },
      async connect() {
        return {
          async query(text: string) {
            executed.push(text);
            if (text.includes('current_role_meta.rolsuper AS current_role_is_superuser')) {
              return { rows: [role], rowCount: 1 } as unknown as QueryResult;
            }
            return { rows: [], rowCount: 0 } as unknown as QueryResult;
          },
          release() {},
        } as never;
      },
      async end() {},
    };
    const db = new PostgresDatabasePool(
      { ...cfg.database, url: 'postgresql://u:p@localhost:5432/amal', sslMode: 'disable' },
      silentLogger,
      mockPool,
    );

    await assert.rejects(() => db.query('SELECT 1'), ServiceUnavailableError);
    assert.equal(executed.length, 1);
    assert.ok(executed[0]?.includes('pg_catalog.pg_has_role'));
  }
});

test('SQL migrations preserve 001-003, include 004 hardening, skip dev seeds in prod, and detect checksum drift', async () => {
  const migrationsDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../../db/migrations');
  const files = await loadMigrationFiles(migrationsDir);

  assert.deepEqual(
    files.map((f) => f.filename),
    [
      '001_initial_amal_schema.sql',
      '002_rls_policies.sql',
      '003_seed_dev.sql',
      '004_migration_tracking_and_security_hardening.sql',
      '005_amal_db_security_audit_remediation.sql',
      '006_amal_db_security_role_and_constraints_correction.sql',
      '007_amal_db_fk_precheck_and_runtime_role_hardening.sql',
      '008_amal_least_privilege_grants_and_precheck_report.sql',
      '009_amal_final_security_hardening.sql',
      '010_tighten_auth_column_update_grants.sql',
      '011_one_primary_qr_record_per_business.sql',
    ],
  );
  assert.equal(files[2]?.isDevSeed, true);

  // Mock in-memory migration tracking ledger
  const ledger = new Map<string, { version: string; filename: string; checksum_sha256: string }>();
  const mockPool: PgPoolLike = {
    async query<T extends Record<string, unknown>>(text: string) {
      if (text.startsWith('SELECT version, filename, checksum_sha256 FROM public.schema_migrations')) {
        return { rows: [...ledger.values()], rowCount: ledger.size } as unknown as QueryResult<T>;
      }
      return { rows: [], rowCount: 0 } as unknown as QueryResult<T>;
    },
    async connect() {
      return {
        async query(text: string, params?: unknown[]) {
          if (text.startsWith('SELECT version, filename, checksum_sha256 FROM public.schema_migrations')) {
            return { rows: [...ledger.values()], rowCount: ledger.size } as unknown as QueryResult;
          }
          if (text.startsWith('INSERT INTO public.schema_migrations') && params) {
            ledger.set(String(params[0]), {
              version: String(params[0]),
              filename: String(params[1]),
              checksum_sha256: String(params[2]),
            });
          }
          return { rows: [], rowCount: 0 } as unknown as QueryResult;
        },
        release() {},
      } as never;
    },
    async end() {},
  };

  const cfg = loadConfig({ NODE_ENV: 'test', LOG_LEVEL: 'silent' });
  const db = new PostgresDatabasePool(
    { ...cfg.database, url: 'postgresql://u:p@localhost:5432/amal', sslMode: 'disable' },
    silentLogger,
    mockPool,
    'migration',
  );

  // Production run skips 003_seed_dev.sql automatically
  const firstRun = await runSafeMigrations(db, silentLogger, {
    migrationsDir,
    nodeEnv: 'production',
    includeDevSeed: false,
  });
  assert.deepEqual(firstRun.applied, [
    '001_initial_amal_schema.sql',
    '002_rls_policies.sql',
    '004_migration_tracking_and_security_hardening.sql',
    '005_amal_db_security_audit_remediation.sql',
    '006_amal_db_security_role_and_constraints_correction.sql',
    '007_amal_db_fk_precheck_and_runtime_role_hardening.sql',
    '008_amal_least_privilege_grants_and_precheck_report.sql',
    '009_amal_final_security_hardening.sql',
    '010_tighten_auth_column_update_grants.sql',
      '011_one_primary_qr_record_per_business.sql',
  ]);
  assert.deepEqual(firstRun.skippedDevSeed, ['003_seed_dev.sql']);

  // Idempotent re-run applies nothing
  const secondRun = await runSafeMigrations(db, silentLogger, {
    migrationsDir,
    nodeEnv: 'production',
    includeDevSeed: false,
  });
  assert.deepEqual(secondRun.applied, []);
  assert.deepEqual(secondRun.alreadyApplied, [
    '001_initial_amal_schema.sql',
    '002_rls_policies.sql',
    '004_migration_tracking_and_security_hardening.sql',
    '005_amal_db_security_audit_remediation.sql',
    '006_amal_db_security_role_and_constraints_correction.sql',
    '007_amal_db_fk_precheck_and_runtime_role_hardening.sql',
    '008_amal_least_privilege_grants_and_precheck_report.sql',
    '009_amal_final_security_hardening.sql',
    '010_tighten_auth_column_update_grants.sql',
      '011_one_primary_qr_record_per_business.sql',
  ]);

  // Refuses modified migration checksum instead of resetting schema
  ledger.set('001', {
    version: '001',
    filename: '001_initial_amal_schema.sql',
    checksum_sha256: 'tampered_checksum',
  });
  await assert.rejects(
    () =>
      runSafeMigrations(db, silentLogger, {
        migrationsDir,
        nodeEnv: 'production',
        includeDevSeed: false,
      }),
    /checksum mismatch/i,
  );
});

test('withTenantTransaction rejects identity and tenant spoofing when membership is inactive/missing', async () => {
  const cfg = loadConfig({ NODE_ENV: 'test', LOG_LEVEL: 'silent' });
  const mockPool: PgPoolLike = {
    async query() {
      return { rows: [], rowCount: 0 } as unknown as QueryResult;
    },
    async connect() {
      return {
        async query(text: string) {
          if (text.includes('current_role_meta.rolsuper AS current_role_is_superuser')) {
            return { rows: [safeDbRole], rowCount: 1 };
          }
          if (text.includes('SELECT 1 FROM public.memberships')) {
            return { rows: [], rowCount: 0 };
          }
          if (text.includes('FROM public.users')) {
            return { rows: [{ id: '11111111-1111-4111-8111-111111111111', is_platform_admin: false }], rowCount: 1 };
          }
          return { rows: [], rowCount: 0 };
        },
        release() {},
      } as never;
    },
    async end() {},
  };

  const db = new PostgresDatabasePool(
    { ...cfg.database, url: 'postgresql://u:p@localhost:5432/amal', sslMode: 'disable' },
    silentLogger,
    mockPool,
  );

  const principal = {
    userId: '11111111-1111-4111-8111-111111111111',
    email: 'user@amal.et',
    isPlatformAdmin: false,
    sessionId: 'sess_1',
  };
  await assert.rejects(
    () =>
      db.withTenantTransaction(
        principal,
        async () => {},
        '99999999-9999-4999-8999-999999999999',
      ),
    /Unauthorized tenant context/i,
  );
});

test('withTenantTransaction rejects platform admin spoofing when principal claims admin but database record is false', async () => {
  const cfg = loadConfig({ NODE_ENV: 'test', LOG_LEVEL: 'silent' });
  const mockPool: PgPoolLike = {
    async query() {
      return { rows: [], rowCount: 0 } as unknown as QueryResult;
    },
    async connect() {
      return {
        async query(text: string) {
          if (text.includes('current_role_meta.rolsuper AS current_role_is_superuser')) {
            return { rows: [safeDbRole], rowCount: 1 };
          }
          if (text.includes('SELECT id FROM public.users')) {
            return { rows: [{ id: '11111111-1111-4111-8111-111111111111' }], rowCount: 1 };
          }
          if (text.includes('SELECT id, is_platform_admin FROM public.users')) {
            return { rows: [{ id: '11111111-1111-4111-8111-111111111111', is_platform_admin: false }], rowCount: 1 };
          }
          return { rows: [], rowCount: 0 };
        },
        release() {},
      } as never;
    },
    async end() {},
  };

  const db = new PostgresDatabasePool(
    { ...cfg.database, url: 'postgresql://u:p@localhost:5432/amal', sslMode: 'disable' },
    silentLogger,
    mockPool,
  );

  const spoofedPrincipal = {
    userId: '11111111-1111-4111-8111-111111111111',
    email: 'attacker@evil.com',
    isPlatformAdmin: true,
    sessionId: 'sess_123',
  };

  await assert.rejects(
    () =>
      db.withTenantTransaction(
        spoofedPrincipal,
        async () => {},
        '22222222-2222-4222-8222-222222222222',
      ),
    /platform-admin status does not match/i,
  );
});


test('withTenantTransaction refuses superuser and BYPASSRLS database connections before tenant lookups', async () => {
  const cfg = loadConfig({ NODE_ENV: 'test', LOG_LEVEL: 'silent' });
  const executed: string[] = [];
  const unsafeRole = { ...safeDbRole, session_role_bypasses_rls: true };
  const mockPool: PgPoolLike = {
    async query() {
      return { rows: [], rowCount: 0 } as unknown as QueryResult;
    },
    async connect() {
      return {
        async query(text: string) {
          executed.push(text);
          if (text.includes('current_role_meta.rolsuper AS current_role_is_superuser')) {
            return { rows: [unsafeRole], rowCount: 1 };
          }
          return { rows: [], rowCount: 0 };
        },
        release() {},
      } as never;
    },
    async end() {},
  };

  const db = new PostgresDatabasePool(
    { ...cfg.database, url: 'postgresql://u:p@localhost:5432/amal', sslMode: 'disable' },
    silentLogger,
    mockPool,
  );

  await assert.rejects(
    () =>
      db.withTenantTransaction(
        {
          userId: '11111111-1111-4111-8111-111111111111',
          email: 'owner@amal.et',
          isPlatformAdmin: false,
          sessionId: 'sess_unsafe_role',
        },
        async () => {},
      ),
    ServiceUnavailableError,
  );

  assert.ok(executed[0]?.includes('current_role_meta.rolsuper AS current_role_is_superuser'));
  assert.equal(executed[1], 'ROLLBACK');
  assert.equal(executed.some((sql) => sql.includes('set_config')), false);
  assert.equal(executed.some((sql) => sql.includes('FROM public.users')), false);

  // Direct pool queries (public menu/auth lookup paths) must enforce the same
  // non-privileged connection boundary before executing application SQL.
  executed.length = 0;
  await assert.rejects(
    () => db.query('SELECT id FROM public.businesses'),
    ServiceUnavailableError,
  );
  assert.ok(executed[0]?.includes('current_role_meta.rolsuper AS current_role_is_superuser'));
  assert.equal(executed.some((sql) => sql.includes('SELECT id FROM public.businesses')), false);
});
