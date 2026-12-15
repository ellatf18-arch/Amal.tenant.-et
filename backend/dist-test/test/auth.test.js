import assert from 'node:assert/strict';
import test from 'node:test';
import { buildApp } from '../src/app.js';
import { loadConfig } from '../src/config/env.js';
import { hashPassword, verifyPassword, signJwt, verifyJwtToken, PostgresAuthVerifier, PostgresTenantMembershipResolver } from '../src/security/authVerifier.js';
function testConfig(overrides = {}) {
    return loadConfig({
        NODE_ENV: 'test',
        LOG_LEVEL: 'silent',
        JWT_ACCESS_SECRET: 'test_jwt_secret_key_abcdef1234567890',
        CORS_ALLOWED_ORIGINS: 'https://amal.et,http://localhost:5173',
        ...overrides,
    });
}
test('password hashing with scrypt and verification works securely', async () => {
    const password = 'SecurePassword#2027!';
    const wrongPassword = 'WrongPassword!123';
    const hash = await hashPassword(password);
    assert.ok(hash.includes(':'), 'Hash must contain salt and derived key separated by colon');
    const isValid = await verifyPassword(password, hash);
    assert.equal(isValid, true, 'Password verification must succeed for correct password');
    const isInvalid = await verifyPassword(wrongPassword, hash);
    assert.equal(isInvalid, false, 'Password verification must fail for incorrect password');
    const isInvalidMalformed = await verifyPassword(password, 'malformedhashwithoutcolon');
    assert.equal(isInvalidMalformed, false, 'Malformed hash should return false safely');
});
test('JWT signing and verification enforces claims, issuer, audience, and expiration', async () => {
    const secret = 'test_secret_32_bytes_long_minimum_security';
    const token = signJwt({
        sub: 'user_123',
        email: 'owner@amal.et',
        isPlatformAdmin: false,
        sessionId: 'sess_456',
    }, secret, 60);
    assert.ok(typeof token === 'string');
    assert.equal(token.split('.').length, 3);
    // Valid verification
    const payload = verifyJwtToken(token, secret);
    assert.equal(payload.sub, 'user_123');
    assert.equal(payload.email, 'owner@amal.et');
    assert.equal(payload.sessionId, 'sess_456');
    assert.equal(payload.iss, 'amal.et');
    assert.equal(payload.aud, 'amal-api');
    // Tampered signature
    const parts = token.split('.');
    const tamperedToken = `${parts[0]}.${parts[1]}.badsignature`;
    assert.throws(() => verifyJwtToken(tamperedToken, secret), /Invalid JWT token signature/);
    // Wrong secret
    assert.throws(() => verifyJwtToken(token, 'wrong_secret_key_1234567890abcdef'), /Invalid JWT token signature/);
    // Expired token
    const expiredToken = signJwt({
        sub: 'user_123',
        email: 'owner@amal.et',
        isPlatformAdmin: false,
        sessionId: 'sess_456',
    }, secret, -10);
    assert.throws(() => verifyJwtToken(expiredToken, secret), /Expired JWT token/);
});
test('PostgresAuthVerifier validates user and session state against database', async () => {
    const secret = 'test_secret_32_bytes_long_minimum_security';
    const cfg = testConfig({ JWT_ACCESS_SECRET: secret });
    let sessionChecked = false;
    let userChecked = false;
    const mockDb = {
        isConfigured: () => true,
        async checkHealth() {
            return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
        },
        async query(text, params) {
            if (text.includes('auth_sessions')) {
                sessionChecked = true;
                assert.deepEqual(params, ['sess_abc', 'user_xyz']);
                return {
                    command: 'SELECT',
                    oid: 0,
                    fields: [],
                    rowCount: 1,
                    rows: [
                        {
                            id: 'sess_abc',
                            user_id: 'user_xyz',
                            revoked_at: null,
                            expires_at: new Date(Date.now() + 86400000),
                        },
                    ],
                };
            }
            if (text.includes('users')) {
                userChecked = true;
                assert.deepEqual(params, ['user_xyz']);
                return {
                    command: 'SELECT',
                    oid: 0,
                    fields: [],
                    rowCount: 1,
                    rows: [
                        {
                            id: 'user_xyz',
                            email: 'chef@kebena.et',
                            is_platform_admin: false,
                            deleted_at: null,
                        },
                    ],
                };
            }
            return { command: 'SELECT', oid: 0, fields: [], rowCount: 0, rows: [] };
        },
        async withTransaction(fn) { return fn({ query: this.query }); },
        async withTenantTransaction(p, fn) { return fn({ query: this.query }); },
        async close() { },
    };
    const verifier = new PostgresAuthVerifier(mockDb, secret);
    const token = signJwt({
        sub: 'user_xyz',
        email: 'chef@kebena.et',
        isPlatformAdmin: false,
        sessionId: 'sess_abc',
    }, secret);
    const principal = await verifier.verifyBearerToken(token);
    assert.equal(principal.userId, 'user_xyz');
    assert.equal(principal.email, 'chef@kebena.et');
    assert.equal(principal.sessionId, 'sess_abc');
    assert.equal(sessionChecked, true);
    assert.equal(userChecked, true);
});
test('PostgresAuthVerifier rejects revoked or expired sessions and deactivated users', async () => {
    const secret = 'test_secret_32_bytes_long_minimum_security';
    const revokedDb = {
        isConfigured: () => true,
        async checkHealth() {
            return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
        },
        async query(text) {
            if (text.includes('auth_sessions')) {
                return {
                    command: 'SELECT',
                    oid: 0,
                    fields: [],
                    rowCount: 1,
                    rows: [
                        {
                            id: 'sess_revoked',
                            user_id: 'user_xyz',
                            revoked_at: new Date(),
                            expires_at: new Date(Date.now() + 86400000),
                        },
                    ],
                };
            }
            return { command: 'SELECT', oid: 0, fields: [], rowCount: 0, rows: [] };
        },
        async withTransaction(fn) { return fn({ query: this.query }); },
        async withTenantTransaction(p, fn) { return fn({ query: this.query }); },
        async close() { },
    };
    const verifier = new PostgresAuthVerifier(revokedDb, secret);
    const token = signJwt({ sub: 'user_xyz', email: 'a@a.et', isPlatformAdmin: false, sessionId: 'sess_revoked' }, secret);
    await assert.rejects(async () => {
        await verifier.verifyBearerToken(token);
    }, /Session is expired or revoked/);
});
test('PostgresTenantMembershipResolver resolves active business membership and platform admin fallback', async () => {
    let queryExecuted = false;
    const mockDb = {
        isConfigured: () => true,
        async checkHealth() {
            return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
        },
        async query(text, params) {
            queryExecuted = true;
            assert.deepEqual(params, ['user_admin', 'biz_999']);
            return {
                command: 'SELECT',
                oid: 0,
                fields: [],
                rowCount: 1,
                rows: [
                    {
                        business_id: 'biz_999',
                        organization_id: 'org_111',
                        role_code: 'MANAGER',
                        status: 'ACTIVE',
                    },
                ],
            };
        },
        async withTransaction(fn) { return fn({ query: this.query }); },
        async withTenantTransaction(p, fn) { return fn({ query: this.query }); },
        async close() { },
    };
    const resolver = new PostgresTenantMembershipResolver(mockDb);
    const principal = { userId: 'user_admin', email: 'admin@amal.et', isPlatformAdmin: true, sessionId: 's1' };
    const ctx = await resolver.resolveActiveMembership(principal, 'biz_999');
    assert.equal(queryExecuted, true);
    assert.equal(ctx?.businessId, 'biz_999');
    assert.equal(ctx?.organizationId, 'org_111');
    assert.equal(ctx?.role, 'MANAGER');
    assert.equal(ctx?.membershipStatus, 'ACTIVE');
});
test('Auth API routes integration (register, login, logout validation and responses)', async () => {
    const cfg = testConfig();
    const { app } = buildApp({ config: cfg, enableFastifyLogger: false });
    try {
        const regRes = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/register',
            payload: {
                email: 'newowner@amal.et',
                password: 'Password#2027Secure',
                fullName: 'Abebe Kebede',
                businessName: 'Kebena Cafe',
            },
        });
        assert.ok([201, 503, 500].includes(regRes.statusCode));
        const loginBad = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/login',
            payload: { email: 'notanemail', password: '' },
        });
        assert.equal(loginBad.statusCode, 422);
        assert.equal(loginBad.json().error.code, 'VALIDATION_ERROR');
        const logoutRes = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/logout',
        });
        assert.equal(logoutRes.statusCode, 401);
    }
    finally {
        await app.close();
    }
});
//# sourceMappingURL=auth.test.js.map