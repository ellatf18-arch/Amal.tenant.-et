import assert from 'node:assert/strict';
import test from 'node:test';
import crypto from 'node:crypto';
import { buildApp } from '../src/app.js';
import { extractBearerToken } from '../src/security/authContext.js';
import { loadConfig } from '../src/config/env.js';
import {
  hashPassword,
  verifyPassword,
  signJwt,
  verifyJwtToken,
  verifyGoogleIdToken,
  PostgresAuthVerifier,
  PostgresTenantMembershipResolver,
} from '../src/security/authVerifier.js';
import type { DatabasePool } from '../src/db/pool.js';
import type { QueryResult, QueryResultRow } from 'pg';

function testConfig(overrides: Record<string, string> = {}) {
  return loadConfig({
    NODE_ENV: 'test',
    LOG_LEVEL: 'silent',
    JWT_ACCESS_SECRET: 'test_jwt_secret_key_abcdef1234567890',
    JWT_ISSUER: 'https://api.amal.et',
    JWT_AUDIENCE: 'amal-platform',
    CORS_ALLOWED_ORIGINS: 'https://amal.et,http://localhost:5173',
    ...overrides,
  });
}



test('Bearer token parser accepts HTTP whitespace and rejects malformed authorization headers', () => {
  assert.equal(
    extractBearerToken({ headers: { authorization: 'Bearer\t  valid-token' } } as never),
    'valid-token',
  );
  assert.throws(
    () => extractBearerToken({ headers: { authorization: 'Basic invalid-token' } } as never),
    /Malformed Authorization Bearer header/,
  );
  assert.throws(
    () => extractBearerToken({ headers: {} } as never),
    /Missing Authorization Bearer header/,
  );
});

test('password hashing with scrypt and verification works securely', async () => {
  const password = 'SecurePassword#2027!';
  const wrongPassword = 'WrongPassword!123';

  const hash = await hashPassword(password);
  assert.ok(hash.includes(':'), 'Hash must contain salt and derived key separated by colon');

  const isValid = await verifyPassword(password, hash);
  assert.equal(isValid, true, 'Password verification must succeed for correct password');

  const isInvalid = await verifyPassword(wrongPassword, hash);
  assert.equal(isInvalid, false, 'Password verification must fail for incorrect password');
});

test('JWT signing and verification enforces strict HS256 algorithm, mandatory claims, issuer, audience, and expiration', async () => {
  const secret = 'test_secret_32_bytes_long_minimum_security';
  const issuer = 'https://api.amal.et';
  const audience = 'amal-platform';

  const token = signJwt(
    {
      sub: 'user_123',
      email: 'owner@amal.et',
      isPlatformAdmin: false,
      sessionId: 'sess_456',
    },
    secret,
    issuer,
    audience,
    60,
  );

  assert.ok(typeof token === 'string');
  assert.equal(token.split('.').length, 3);

  // Valid verification
  const payload = verifyJwtToken(token, secret, issuer, audience);
  assert.equal(payload.sub, 'user_123');
  assert.equal(payload.email, 'owner@amal.et');
  assert.equal(payload.sessionId, 'sess_456');
  assert.equal(payload.iss, issuer);
  assert.equal(payload.aud, audience);
  assert.equal(typeof payload.iat, 'number');
  assert.equal(typeof payload.exp, 'number');

  // Reject unsupported algorithm (e.g. none / RS256)
  const headerNone = Buffer.from(JSON.stringify({ alg: 'none', typ: 'JWT' })).toString('base64url');
  const bodyB64 = token.split('.')[1] ?? '';
  const forgedNoneToken = `${headerNone}.${bodyB64}.fakesig`;
  assert.throws(() => verifyJwtToken(forgedNoneToken, secret, issuer, audience), /Only HS256 is permitted/);

  // Reject issuer mismatch
  assert.throws(() => verifyJwtToken(token, secret, 'https://evil.issuer.com', audience), /Invalid or missing JWT claim: iss/);

  // Reject audience mismatch
  assert.throws(() => verifyJwtToken(token, secret, issuer, 'wrong-audience'), /Invalid or missing JWT claim: aud/);

  // Expired token
  const expiredToken = signJwt(
    {
      sub: 'user_123',
      email: 'owner@amal.et',
      isPlatformAdmin: false,
      sessionId: 'sess_456',
    },
    secret,
    issuer,
    audience,
    -10, // expired
  );
  assert.throws(() => verifyJwtToken(expiredToken, secret, issuer, audience), /issue time or expiration is invalid/);
});

test('PostgresAuthVerifier validates token hash, user, and active session state against database', async () => {
  const secret = 'test_secret_32_bytes_long_minimum_security';
  const issuer = 'https://api.amal.et';
  const audience = 'amal-platform';

  const token = signJwt(
    {
      sub: '11111111-1111-4111-8111-111111111111',
      email: 'chef@kebena.et',
      isPlatformAdmin: false,
      sessionId: '22222222-2222-4222-8222-222222222222',
    },
    secret,
    issuer,
    audience,
  );

  const expectedTokenHash = crypto.createHash('sha256').update(token).digest('hex');

  let sessionChecked = false;
  let userChecked = false;

  const mockDb: DatabasePool = {
    isConfigured: () => true,
    async checkHealth() {
      return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
    },
    async query(text: string, params?: readonly unknown[]) {
      if (text.includes('auth_sessions')) {
        sessionChecked = true;
        assert.deepEqual(params, ['22222222-2222-4222-8222-222222222222', '11111111-1111-4111-8111-111111111111']);
        return {
          command: 'SELECT',
          oid: 0,
          fields: [],
          rowCount: 1,
          rows: [
            {
              id: '22222222-2222-4222-8222-222222222222',
              user_id: '11111111-1111-4111-8111-111111111111',
              token_hash: expectedTokenHash,
              revoked_at: null,
              expires_at: new Date(Date.now() + 86400000),
            },
          ],
        } as QueryResult<any>;
      }
      if (text.includes('users')) {
        userChecked = true;
        assert.deepEqual(params, ['11111111-1111-4111-8111-111111111111']);
        return {
          command: 'SELECT',
          oid: 0,
          fields: [],
          rowCount: 1,
          rows: [
            {
              id: '11111111-1111-4111-8111-111111111111',
              email: 'chef@kebena.et',
              is_platform_admin: false,
              deleted_at: null,
            },
          ],
        } as QueryResult<any>;
      }
      return { command: 'SELECT', oid: 0, fields: [], rowCount: 0, rows: [] } as QueryResult<any>;
    },
    async withTransaction<T>(fn: any) { return fn({ query: this.query }); },
    async withUserTransaction<T>(userId: string, fn: any) { return fn({ query: this.query }); },
    async withNewUserTransaction<T>(userId: string, fn: any) { return fn({ query: this.query }); },
    async withTenantTransaction<T>(p: any, fn: any) { return fn({ query: this.query }); },
    async close() {},
  };

  const verifier = new PostgresAuthVerifier(mockDb, secret, issuer, audience);
  const principal = await verifier.verifyBearerToken(token);
  assert.equal(principal.userId, '11111111-1111-4111-8111-111111111111');
  assert.equal(principal.email, 'chef@kebena.et');
  assert.equal(principal.sessionId, '22222222-2222-4222-8222-222222222222');
  assert.equal(sessionChecked, true);
  assert.equal(userChecked, true);
});

test('verifyGoogleIdToken validates Google ID tokens or fails closed when unconfigured', async () => {
  // Unconfigured client ID throws ServiceUnavailableError
  await assert.rejects(async () => {
    await verifyGoogleIdToken('header.payload.sig', '');
  }, /Google Sign-In is not configured/);

  // Malformed ID token
  await assert.rejects(async () => {
    await verifyGoogleIdToken('malformedtoken', 'client_123');
  }, /Malformed Google ID token structure/);
});



test('authenticated workspace discovery returns only active business memberships for the signed-in user', async () => {
  const cfg = testConfig();
  const principal = {
    userId: '11111111-1111-4111-8111-111111111111',
    email: 'owner@amal.et',
    isPlatformAdmin: false,
    sessionId: '22222222-2222-4222-8222-222222222222',
  };
  const rows = [
    {
      business_id: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
      name: 'Kebena Coffee',
      slug: 'kebena-coffee',
      city: 'Jimma',
      role_code: 'OWNER',
    },
    {
      business_id: 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
      name: 'Abdi Restaurant',
      slug: 'abdi-restaurant',
      city: 'Jimma',
      role_code: 'MANAGER',
    },
  ];
  const queryCalls: Array<{ sql: string; params?: readonly unknown[] }> = [];
  const client = {
    async query<T extends QueryResultRow = QueryResultRow>(sql: string, params?: readonly unknown[]) {
      queryCalls.push(params === undefined ? { sql } : { sql, params });
      const profileRow = {
        id: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
        name: 'Kebena Coffee',
        slug: 'kebena-coffee',
        city: 'Jimma',
        address: 'Jimma town',
        phone: '+251911223344',
        is_published: false,
        opening_hours: '',
        is_open: true,
        tagline_en: '',
        tagline_am: '',
        tagline_om: '',
        whatsapp_handle: null,
        telegram_handle: null,
        direct_telebirr_number: null,
        direct_cbe_birr_number: null,
        direct_cbe_account: null,
      };
      const selectedRows = sql.includes('JOIN public.businesses b')
        ? rows
        : sql.includes('FROM public.memberships m')
          ? [{
              business_id: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
              organization_id: null,
              role_code: 'OWNER',
              status: 'ACTIVE',
            }]
          : sql.startsWith('UPDATE public.businesses')
            ? [{ ...profileRow, name: String(params?.[0] ?? profileRow.name) }]
            : sql.includes('FROM public.businesses')
              ? [profileRow]
              : [];
      return {
        command: 'SELECT',
        oid: 0,
        fields: [],
        rowCount: selectedRows.length,
        rows: selectedRows as unknown as T[],
      } as QueryResult<T>;
    },
  };
  const db = {
    isConfigured: () => true,
    async checkHealth() {
      return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
    },
    async query() {
      return { command: 'SELECT', oid: 0, fields: [], rowCount: 0, rows: [] } as QueryResult<any>;
    },
    async withTransaction<T>(fn: (client: any) => Promise<T>) { return fn(client); },
    async withUserTransaction<T>(userId: string, fn: (client: any) => Promise<T>) {
      assert.equal(userId, principal.userId);
      return fn(client);
    },
    async withNewUserTransaction<T>(_userId: string, fn: (client: any) => Promise<T>) { return fn(client); },
    async withTenantTransaction<T>(_principal: any, fn: (client: any) => Promise<T>) { return fn(client); },
    async close() {},
  } as unknown as DatabasePool;

  const { app } = buildApp({
    config: cfg,
    db,
    authVerifier: { async verifyBearerToken() { return principal; } },
    auditService: { async record() {} },
    enableFastifyLogger: false,
  });

  try {
    const response = await app.inject({
      method: 'GET',
      url: '/api/v1/businesses/me/workspaces',
      headers: { authorization: 'Bearer verified-test-token' },
    });
    assert.equal(response.statusCode, 200);
    assert.deepEqual(response.json().workspaces, [
      {
        businessId: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
        name: 'Kebena Coffee',
        slug: 'kebena-coffee',
        city: 'Jimma',
        role: 'OWNER',
      },
      {
        businessId: 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb',
        name: 'Abdi Restaurant',
        slug: 'abdi-restaurant',
        city: 'Jimma',
        role: 'MANAGER',
      },
    ]);
    assert.deepEqual(queryCalls[0]?.params, [principal.userId]);
    assert.match(queryCalls[0]?.sql ?? '', /m\.status = 'ACTIVE'/);
    assert.match(queryCalls[0]?.sql ?? '', /m\.user_id = \$1/);

    const profileResponse = await app.inject({
      method: 'GET',
      url: '/api/v1/businesses/me/profile',
      headers: {
        authorization: 'Bearer verified-test-token',
        'x-amal-business-id': 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
      },
    });
    assert.equal(profileResponse.statusCode, 200);
    assert.equal(profileResponse.json().business.name, 'Kebena Coffee');

    const patchResponse = await app.inject({
      method: 'PATCH',
      url: '/api/v1/businesses/me/profile',
      headers: {
        authorization: 'Bearer verified-test-token',
        'x-amal-business-id': 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
      },
      payload: {
        name: 'Kebena Coffee Updated',
        directTelebirrNumber: '0911223344',
        isOpen: true,
      },
    });
    assert.equal(patchResponse.statusCode, 200);
    assert.equal(patchResponse.json().business.name, 'Kebena Coffee Updated');
  } finally {
    await app.close();
  }
});

test('loadConfig requires secure JWT secret in production mode (fail closed)', () => {
  assert.throws(() => {
    testConfig({ NODE_ENV: 'production', JWT_ACCESS_SECRET: 'short' });
  }, /JWT_ACCESS_SECRET of at least 32 characters is strictly required in production/);
});
