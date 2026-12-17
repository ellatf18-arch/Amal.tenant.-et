import assert from 'node:assert/strict';
import test from 'node:test';
import type { QueryResult, QueryResultRow } from 'pg';
import type { DatabasePool, DatabaseClient } from '../src/db/pool.js';
import { ForbiddenError } from '../src/errors/appError.js';
import type { AuthenticatedPrincipal } from '../src/security/authContext.js';
import { PostgresTenantMembershipResolver } from '../src/security/authVerifier.js';

const userId = '11111111-1111-4111-8111-111111111111';
const businessA = 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa';
const businessB = 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb';

const principal: AuthenticatedPrincipal = {
  userId,
  email: 'owner@amal.et',
  isPlatformAdmin: false,
  sessionId: '22222222-2222-4222-8222-222222222222',
};

interface MembershipRow extends QueryResultRow {
  business_id: string;
  organization_id: string | null;
  role_code: string;
  status: string;
}

function makeDatabase(rows: MembershipRow[]) {
  const calls: Array<{ sql: string; params?: readonly unknown[] }> = [];
  const client: DatabaseClient = {
    async query<T extends QueryResultRow = QueryResultRow>(sql: string, params?: readonly unknown[]) {
      calls.push(params === undefined ? { sql } : { sql, params });
      return {
        command: 'SELECT',
        oid: 0,
        fields: [],
        rowCount: rows.length,
        rows: rows as unknown as T[],
      } as QueryResult<T>;
    },
  };
  const db = {
    async withUserTransaction(_userId: string, fn: (client: DatabaseClient) => Promise<unknown>) {
      return fn(client);
    },
  } as unknown as DatabasePool;
  return { db, calls };
}

function membership(businessId: string, role = 'OWNER'): MembershipRow {
  return {
    business_id: businessId,
    organization_id: null,
    role_code: role,
    status: 'ACTIVE',
  };
}

test('multi-business users must explicitly select a workspace; resolver never picks the first row', async () => {
  const { db, calls } = makeDatabase([membership(businessA), membership(businessB)]);
  const resolver = new PostgresTenantMembershipResolver(db);

  await assert.rejects(
    () => resolver.resolveActiveMembership(principal),
    (error: unknown) => error instanceof ForbiddenError && /X-AMAL-BUSINESS-ID/.test(error.message),
  );
  assert.match(calls[0]?.sql ?? '', /LIMIT 2/);
  assert.deepEqual(calls[0]?.params, [userId]);
});

test('explicit workspace selection is parameterized and returns only the selected active membership', async () => {
  const { db, calls } = makeDatabase([membership(businessB, 'MANAGER')]);
  const resolver = new PostgresTenantMembershipResolver(db);

  const tenant = await resolver.resolveActiveMembership(principal, businessB);

  assert.equal(tenant?.businessId, businessB);
  assert.equal(tenant?.role, 'MANAGER');
  assert.match(calls[0]?.sql ?? '', /m\.business_id = \$2/);
  assert.deepEqual(calls[0]?.params, [userId, businessB]);
});

test('a selected business without an active membership is denied', async () => {
  const { db } = makeDatabase([]);
  const resolver = new PostgresTenantMembershipResolver(db);

  assert.equal(await resolver.resolveActiveMembership(principal, businessA), null);
});

test('a user with exactly one active business retains the simple single-workspace flow', async () => {
  const { db } = makeDatabase([membership(businessA)]);
  const resolver = new PostgresTenantMembershipResolver(db);

  const tenant = await resolver.resolveActiveMembership(principal);

  assert.equal(tenant?.businessId, businessA);
  assert.equal(tenant?.role, 'OWNER');
});

test('platform admins resolve to the platform role rather than an arbitrary tenant role', async () => {
  const { db, calls } = makeDatabase([membership(businessA)]);
  const resolver = new PostgresTenantMembershipResolver(db);
  const admin = { ...principal, isPlatformAdmin: true };

  const tenant = await resolver.resolveActiveMembership(admin);

  assert.equal(tenant?.role, 'PLATFORM_ADMIN');
  assert.equal(calls.length, 0);
});
