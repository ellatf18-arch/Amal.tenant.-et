import assert from 'node:assert/strict';
import test from 'node:test';
import { buildApp } from '../src/app.js';
import { loadConfig } from '../src/config/env.js';
import type { DatabaseClient, DatabasePool, PgPoolLike } from '../src/db/pool.js';
import type { AuthenticatedPrincipal } from '../src/security/authContext.js';
import type { AuditService, AuditEventInput } from '../src/security/audit.js';
import type { QueryResult, QueryResultRow } from 'pg';

function testConfig(overrides: Record<string, string> = {}) {
  return loadConfig({
    NODE_ENV: 'test',
    LOG_LEVEL: 'silent',
    CORS_ALLOWED_ORIGINS: 'https://amal.et,http://localhost:5173',
    RATE_LIMIT_WINDOW_MS: '60000',
    RATE_LIMIT_MAX: '20',
    RATE_LIMIT_AUTH_MAX: '3',
    ...overrides,
  });
}

test('server starts on ephemeral port and responds to live HTTP /health', async () => {
  const cfg = testConfig({ HOST: '127.0.0.1', PORT: '0' });
  const { app } = buildApp({ config: cfg, enableFastifyLogger: false });

  const address = await app.listen({ host: '127.0.0.1', port: 0 });
  try {
    const res = await fetch(`${address}/health`);
    assert.equal(res.status, 200);
    const body = (await res.json()) as {
      status: string;
      service: string;
      database: { status: string; configured: boolean };
    };
    assert.equal(body.status, 'ok');
    assert.equal(body.service, 'amal-backend');
    assert.equal(body.database.status, 'not_configured');
    assert.equal(body.database.configured, false);
  } finally {
    await app.close();
  }
});

test('health readiness returns 503 when DB is required or unreachable', async () => {
  const cfgRequired = testConfig({ DB_REQUIRED: 'true', DATABASE_URL: 'postgresql://u:p@localhost:5432/amal', DB_SSL_MODE: 'disable' });
  const failingPool: PgPoolLike = {
    async query() {
      throw new Error('connect ECONNREFUSED postgresql://u:TopSecretPass@localhost:5432/amal');
    },
    async connect() {
      throw new Error('connect ECONNREFUSED');
    },
    async end() {},
  };

  const { app } = buildApp({ config: cfgRequired, pgPool: failingPool, enableFastifyLogger: false });
  try {
    const healthRes = await app.inject({ method: 'GET', url: '/api/v1/health' });
    assert.equal(healthRes.statusCode, 200);
    const healthJson = healthRes.json();
    assert.equal(healthJson.status, 'degraded');
    assert.equal(healthJson.database.status, 'unreachable');

    const readyRes = await app.inject({ method: 'GET', url: '/health/ready' });
    assert.equal(readyRes.statusCode, 503);
    const readyBodyText = readyRes.body;
    assert.equal(readyBodyText.includes('TopSecretPass'), false);
    assert.equal(readyBodyText.includes('ECONNREFUSED'), false);
    assert.equal(readyRes.json().error.code, 'SERVICE_UNAVAILABLE');
  } finally {
    await app.close();
  }
});

test('security headers, cache-control, request id, and strict CORS allowlist are enforced', async () => {
  const cfg = testConfig();
  const { app } = buildApp({ config: cfg, enableFastifyLogger: false });

  try {
    // Allowed origin + custom X-Request-Id
    const okRes = await app.inject({
      method: 'GET',
      url: '/api/v1',
      headers: {
        origin: 'https://amal.et',
        'x-request-id': 'req_amal_trace_001',
      },
    });
    assert.equal(okRes.statusCode, 200);
    assert.equal(okRes.headers['x-request-id'], 'req_amal_trace_001');
    assert.equal(okRes.headers['x-content-type-options'], 'nosniff');
    assert.equal(okRes.headers['referrer-policy'], 'no-referrer');
    assert.equal(okRes.headers['content-security-policy'], "default-src 'none'; frame-ancestors 'none'");
    assert.equal(okRes.headers['cross-origin-resource-policy'], 'same-site');
    assert.equal(okRes.headers['access-control-allow-origin'], 'https://amal.et');
    assert.equal(okRes.headers['x-powered-by'], undefined);

    // Workspace selection must be available to browser clients on CORS preflight.
    const workspacePreflight = await app.inject({
      method: 'OPTIONS',
      url: '/api/v1/businesses',
      headers: {
        origin: 'https://amal.et',
        'access-control-request-method': 'GET',
        'access-control-request-headers': 'authorization,x-amal-business-id',
      },
    });
    assert.equal(workspacePreflight.statusCode, 204);
    assert.match(
      String(workspacePreflight.headers['access-control-allow-headers']),
      /X-AMAL-BUSINESS-ID/i,
    );

    // Disallowed CORS preflight rejected with 403
    const badPreflight = await app.inject({
      method: 'OPTIONS',
      url: '/api/v1/public/m/kebena',
      headers: {
        origin: 'https://evil.attacker.example',
      },
    });
    assert.equal(badPreflight.statusCode, 403);
    assert.equal(badPreflight.headers['access-control-allow-origin'], undefined);

    // Sensitive routes emit no-store cache headers
    const authRes = await app.inject({
      method: 'POST',
      url: '/api/v1/auth/login',
      payload: { email: 'owner@kebena.et', password: 'Password#2027' },
    });
    assert.equal(authRes.headers['cache-control'], 'no-store');
  } finally {
    await app.close();
  }
});

test('request validation rejects malformed slugs, unknown fields, and bad JSON safely', async () => {
  const cfg = testConfig();
  const { app } = buildApp({ config: cfg, enableFastifyLogger: false });

  try {
    const badSlug = await app.inject({
      method: 'GET',
      url: '/api/v1/public/m/INVALID_SLUG!',
    });
    assert.equal(badSlug.statusCode, 422);
    assert.equal(badSlug.json().error.code, 'VALIDATION_ERROR');
    assert.ok(badSlug.json().error.requestId);

    // Client attempts to inject client-supplied role/userId field -> strict Zod rejects extra keys
    const injectedRoleBody = await app.inject({
      method: 'POST',
      url: '/api/v1/auth/register',
      payload: {
        email: 'owner@kebena.et',
        password: 'Password#2027',
        fullName: 'Dawit Bekele',
        role: 'PLATFORM_ADMIN',
      },
    });
    assert.equal(injectedRoleBody.statusCode, 422);
    assert.equal(injectedRoleBody.json().error.code, 'VALIDATION_ERROR');

    // Malformed JSON
    const badJson = await app.inject({
      method: 'POST',
      url: '/api/v1/auth/login',
      headers: { 'content-type': 'application/json' },
      payload: '{"email": ',
    });
    assert.equal(badJson.statusCode, 400);
    assert.equal(badJson.json().error.code, 'BAD_REQUEST');
  } finally {
    await app.close();
  }
});

test('centralized error handler sanitizes unhandled errors and protects 404 routes', async () => {
  const cfg = testConfig();
  const { app } = buildApp({ config: cfg, enableFastifyLogger: false });

  app.get('/__test/boom', async () => {
    throw new Error('Unhandled failure postgresql://admin:LeakSecret@host/db');
  });

  try {
    const boomRes = await app.inject({ method: 'GET', url: '/__test/boom' });
    assert.equal(boomRes.statusCode, 500);
    assert.equal(boomRes.body.includes('LeakSecret'), false);
    assert.equal(boomRes.body.includes('postgresql://'), false);
    assert.equal(boomRes.json().error.code, 'INTERNAL_ERROR');

    const notFoundRes = await app.inject({ method: 'GET', url: '/api/v1/nonexistent' });
    assert.equal(notFoundRes.statusCode, 404);
    assert.equal(notFoundRes.json().error.code, 'NOT_FOUND');
  } finally {
    await app.close();
  }
});

test('rate limiter enforces auth thresholds, emits headers, and resets after window', async () => {
  let fakeNow = 1_700_000_000_000;
  const cfg = testConfig({ RATE_LIMIT_AUTH_MAX: '2', RATE_LIMIT_WINDOW_MS: '10000' });
  const { app } = buildApp({
    config: cfg,
    nowProvider: () => fakeNow,
    enableFastifyLogger: false,
  });

  try {
    const r1 = await app.inject({ method: 'POST', url: '/api/v1/auth/password-reset/request', payload: { email: 'a@amal.et' } });
    assert.ok([200, 503].includes(r1.statusCode));
    assert.equal(r1.headers['x-ratelimit-limit'], '2');
    assert.equal(r1.headers['x-ratelimit-remaining'], '1');

    const r2 = await app.inject({ method: 'POST', url: '/api/v1/auth/password-reset/request', payload: { email: 'a@amal.et' } });
    assert.ok([200, 503].includes(r2.statusCode));
    assert.equal(r2.headers['x-ratelimit-remaining'], '0');

    const r3 = await app.inject({ method: 'POST', url: '/api/v1/auth/password-reset/request', payload: { email: 'a@amal.et' } });
    assert.equal(r3.statusCode, 429);
    assert.equal(r3.json().error.code, 'RATE_LIMIT_EXCEEDED');
    assert.ok(Number(r3.headers['retry-after']) >= 1);

    // Advance window -> allowed again
    fakeNow += 11_000;
    const r4 = await app.inject({ method: 'POST', url: '/api/v1/auth/password-reset/request', payload: { email: 'a@amal.et' } });
    assert.ok([200, 503].includes(r4.statusCode));
    assert.equal(r4.headers['x-ratelimit-remaining'], '1');
  } finally {
    await app.close();
  }
});

test('protected tenant and admin routes fail closed without Bearer authentication', async () => {
  const cfg = testConfig();
  const { app } = buildApp({ config: cfg, enableFastifyLogger: false });

  try {
    const patchRes = await app.inject({
      method: 'PATCH',
      url: '/api/v1/businesses/me/profile',
      headers: {
        'x-user-id': 'spoofed-owner',
        'x-role': 'OWNER',
      },
      payload: { name: 'Spoofed' },
    });
    assert.equal(patchRes.statusCode, 401);
    assert.equal(patchRes.json().error.code, 'AUTHENTICATION_REQUIRED');

    const adminRes = await app.inject({
      method: 'GET',
      url: '/api/v1/admin/tenants',
    });
    assert.equal(adminRes.statusCode, 401);

    for (const url of [
      '/api/v1/businesses/me/categories',
      '/api/v1/businesses/me/products',
      '/api/v1/businesses/me/qr',
      '/api/v1/businesses/me/qr.svg',
    ]) {
      const protectedRes = await app.inject({ method: 'GET', url });
      assert.equal(protectedRes.statusCode, 401, `${url} must require authentication`);
    }

    const publishRes = await app.inject({ method: 'POST', url: '/api/v1/businesses/me/publish' });
    assert.equal(publishRes.statusCode, 401);
  } finally {
    await app.close();
  }
});


test('registration atomically creates an owner business and membership when requested', async () => {
  const cfg = testConfig();
  const auditEvents: AuditEventInput[] = [];
  const insertedStatements: string[] = [];
  const makeResult = <T extends QueryResultRow>(rows: T[]): QueryResult<T> =>
    ({
      command: 'SELECT',
      oid: 0,
      fields: [],
      rowCount: rows.length,
      rows,
    }) as QueryResult<T>;

  const db: DatabasePool = {
    isConfigured: () => true,
    async checkHealth() {
      return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'test' };
    },
    async query<T extends QueryResultRow = QueryResultRow>() {
      return makeResult<T>([]);
    },
    async withTransaction<T>(fn: (client: DatabaseClient) => Promise<T>) {
      return fn({ query: async <R extends QueryResultRow = QueryResultRow>() => makeResult<R>([]) });
    },
    async withUserTransaction<T>(_userId: string, fn: (client: DatabaseClient) => Promise<T>) {
      return fn({ query: async <R extends QueryResultRow = QueryResultRow>() => makeResult<R>([]) });
    },
    async withNewUserTransaction<T>(userId: string, fn: (client: DatabaseClient) => Promise<T>) {
      const client = {
        async query<R extends QueryResultRow = QueryResultRow>(sql: string, params: ReadonlyArray<unknown> = []) {
          insertedStatements.push(sql);
          if (sql.includes('INSERT INTO public.users')) {
            return makeResult<R>([{
              id: userId,
              email: String(params[1]),
              full_name: String(params[3]),
              is_platform_admin: false,
            } as unknown as R]);
          }
          if (sql.includes('FROM public.business_categories')) {
            return makeResult<R>([{
              id: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
              code: 'RESTAURANT',
              supports_menu_catalog: true,
            } as unknown as R]);
          }
          if (sql.includes("FROM public.roles WHERE code = 'OWNER'")) {
            return makeResult<R>([{ id: 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb' } as unknown as R]);
          }
          if (sql.includes('INSERT INTO public.businesses')) {
            return makeResult<R>([{
              id: 'cccccccc-cccc-4ccc-8ccc-cccccccccccc',
              slug: String(params[2]),
              name: String(params[3]),
              city: String(params[4]),
              address: String(params[5]),
              phone: String(params[6]),
              is_published: false,
            } as unknown as R]);
          }
          return makeResult<R>([]);
        },
      };
      return fn(client);
    },
    async withTenantTransaction<T>(
      _principal: AuthenticatedPrincipal,
      fn: (client: DatabaseClient) => Promise<T>,
      _businessId?: string | null,
    ) {
      return fn({ query: async <R extends QueryResultRow = QueryResultRow>() => makeResult<R>([]) });
    },
    async close() {},
  };

  const auditService: AuditService = {
    async record(event) {
      auditEvents.push(event);
    },
  };
  const { app } = buildApp({ config: cfg, db, auditService, enableFastifyLogger: false });

  try {
    const incomplete = await app.inject({
      method: 'POST',
      url: '/api/v1/auth/register',
      payload: {
        email: 'owner@amal.et',
        password: 'Password#2027',
        fullName: 'AMAL Owner',
        createNewBusiness: true,
        businessName: 'Kebena Coffee',
        categoryCode: 'RESTAURANT',
        phone: '+251911223344',
      },
    });
    assert.equal(incomplete.statusCode, 422);

    const response = await app.inject({
      method: 'POST',
      url: '/api/v1/auth/register',
      payload: {
        email: 'owner@amal.et',
        password: 'Password#2027',
        fullName: 'AMAL Owner',
        createNewBusiness: true,
        businessName: 'Kebena Coffee',
        categoryCode: 'RESTAURANT',
        businessAddress: 'Jimma, Oromia',
        city: 'Jimma',
        phone: '+251911223344',
      },
    });

    assert.equal(response.statusCode, 201);
    const body = response.json();
    assert.equal(body.success, true);
    assert.equal(body.user.email, 'owner@amal.et');
    assert.equal(body.business.name, 'Kebena Coffee');
    assert.equal(body.business.categoryCode, 'RESTAURANT');
    assert.equal(body.business.city, 'Jimma');
    assert.equal(body.business.published, false);
    assert.match(body.business.slug, /^kebena-coffee-[a-f0-9]{6}$/);
    assert.ok(insertedStatements.some((sql) => sql.includes('INSERT INTO public.auth_sessions')));
    assert.ok(insertedStatements.some((sql) => sql.includes('INSERT INTO public.businesses')));
    assert.ok(insertedStatements.some((sql) => sql.includes('INSERT INTO public.memberships')));
    assert.equal(auditEvents.some((event) => event.action === 'BUSINESS_REGISTERED'), true);
  } finally {
    await app.close();
  }
});
