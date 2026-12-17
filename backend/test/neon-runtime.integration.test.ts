import assert from 'node:assert/strict';
import test from 'node:test';
import { loadConfig } from '../src/config/env.js';
import { PostgresDatabasePool } from '../src/db/pool.js';
import { createStructuredLogger } from '../src/logging/logger.js';

const runtimeUrl = process.env.AMAL_NEON_RUNTIME_DATABASE_URL?.trim();

test(
  'PostgreSQL runtime connection enforces a safe role and isolates concurrent transaction-local tenant identities',
  { skip: !runtimeUrl ? 'Set AMAL_NEON_RUNTIME_DATABASE_URL to a dedicated non-privileged amal_app_runtime login' : false },
  async () => {
    const config = loadConfig({
      NODE_ENV: 'test',
      LOG_LEVEL: 'silent',
      DATABASE_URL: runtimeUrl,
      DB_REQUIRED: 'true',
      DB_SSL_MODE: process.env.AMAL_RUNTIME_DATABASE_SSL_MODE?.trim() || 'require',
      DB_POOL_MAX: '2',
      DB_CONNECT_TIMEOUT_MS: '10000',
      DB_STATEMENT_TIMEOUT_MS: '10000',
    });
    const db = new PostgresDatabasePool(config.database, createStructuredLogger('silent'));

    try {
      const health = await db.checkHealth();
      assert.equal(health.status, 'connected', health.detail);

      const userA = '10000000-0000-4000-8000-000000000001';
      const userB = '10000000-0000-4000-8000-000000000003';

      const readIdentity = (userId: string) =>
        db.withNewUserTransaction(userId, async (client) => {
          await client.query('SELECT pg_sleep(0.15)');
          const result = await client.query<{
            app_user_id: string | null;
            app_business_id: string | null;
            current_user_name: string;
            session_user_name: string;
          }>(`
            SELECT
              NULLIF(current_setting('app.current_user_id', true), '') AS app_user_id,
              NULLIF(current_setting('app.current_business_id', true), '') AS app_business_id,
              current_user::TEXT AS current_user_name,
              session_user::TEXT AS session_user_name
          `);
          return result.rows[0];
        });

      const [identityA, identityB] = await Promise.all([readIdentity(userA), readIdentity(userB)]);
      assert.equal(identityA?.app_user_id, userA);
      assert.equal(identityB?.app_user_id, userB);
      assert.equal(identityA?.app_business_id, null);
      assert.equal(identityB?.app_business_id, null);
      assert.equal(identityA?.current_user_name, identityA?.session_user_name);
      assert.equal(identityB?.current_user_name, identityB?.session_user_name);

      // Transaction-local identity must be cleared before a pooled connection is reused.
      const afterTransactions = await db.getRuntimeSecurityContext();
      assert.equal(afterTransactions.appUserId, null);
      assert.equal(afterTransactions.appBusinessId, null);
      assert.equal(afterTransactions.currentUser, afterTransactions.sessionUser);
    } finally {
      await db.close();
    }
  },
);
