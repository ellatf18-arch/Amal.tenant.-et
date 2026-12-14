import assert from 'node:assert/strict';
import test from 'node:test';
import pg from 'pg';
import { createStructuredLogger } from '../src/logging/logger.js';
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
            // 1. Verify connection identity and runtime role privileges
            const roleRes = await client.query('SELECT current_user::TEXT AS current_user, session_user::TEXT AS session_user');
            assert.ok(roleRes.rows[0]);
            console.log('Connected PostgreSQL Runtime Role:', roleRes.rows[0]);
            // 2. Verify RLS table enforcement
            const rlsRes = await client.query(`
        SELECT tablename, rowsecurity 
        FROM pg_tables 
        WHERE schemaname = 'public' AND rowsecurity = true
      `);
            assert.ok((rlsRes.rowCount ?? 0) > 0);
        }
        finally {
            client.release();
        }
    }
    finally {
        await pool.end();
    }
});
//# sourceMappingURL=pg-integration.test.js.map