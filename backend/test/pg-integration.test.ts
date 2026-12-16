import assert from 'node:assert/strict';
import test from 'node:test';
import pg from 'pg';
import { PostgresDatabasePool } from '../src/db/pool.js';
import { createStructuredLogger } from '../src/logging/logger.js';
import { loadConfig } from '../src/config/env.js';

const logger = createStructuredLogger('silent');

test('PostgreSQL Real Integration Test Harness (AMAL Phase 4.2)', async (t) => {
  const dbUrl = process.env.AMAL_TEST_DATABASE_URL;
  if (!dbUrl) {
    t.skip('Skipping real PostgreSQL integration tests: AMAL_TEST_DATABASE_URL is not configured in environment. Container lacks local PostgreSQL daemon; tests run via mock stubs.');
    return;
  }

  const pool = new pg.Pool({ connectionString: dbUrl });
  try {
    const client = await pool.connect();
    try {
      // 1. Verify both effective and original login roles are non-privileged.
      const roleRes = await client.query(`
        SELECT
          current_user::TEXT AS current_user,
          session_user::TEXT AS session_user,
          current_role_meta.rolsuper AS current_is_superuser,
          current_role_meta.rolbypassrls AS current_bypasses_rls,
          session_role_meta.rolsuper AS session_is_superuser,
          session_role_meta.rolbypassrls AS session_bypasses_rls
        FROM pg_catalog.pg_roles AS current_role_meta
        JOIN pg_catalog.pg_roles AS session_role_meta
          ON session_role_meta.rolname = session_user
        WHERE current_role_meta.rolname = current_user
      `);
      assert.ok(roleRes.rows[0]);
      assert.equal(roleRes.rows[0].current_is_superuser, false);
      assert.equal(roleRes.rows[0].current_bypasses_rls, false);
      assert.equal(roleRes.rows[0].session_is_superuser, false);
      assert.equal(roleRes.rows[0].session_bypasses_rls, false);
      console.log('Connected PostgreSQL tenant-safe role:', {
        current_user: roleRes.rows[0].current_user,
        session_user: roleRes.rows[0].session_user,
      });

      // 2. Verify RLS table enforcement
      const rlsRes = await client.query(`
        SELECT tablename, rowsecurity 
        FROM pg_tables 
        WHERE schemaname = 'public' AND rowsecurity = true
      `);
      assert.ok((rlsRes.rowCount ?? 0) > 0);
    } finally {
      client.release();
    }
  } finally {
    await pool.end();
  }
});
