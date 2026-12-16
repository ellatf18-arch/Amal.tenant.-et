import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import test from 'node:test';
import { OAuth2Client } from 'google-auth-library';
import { buildApp } from '../src/app.js';
import { loadConfig } from '../src/config/env.js';
import { AuthenticationError, ServiceUnavailableError, } from '../src/errors/appError.js';
import { hashPassword, PostgresAuthVerifier, PostgresTenantMembershipResolver, signJwt, verifyGoogleIdToken, verifyJwtToken, } from '../src/security/authVerifier.js';
const TEST_JWT_SECRET = 'test_jwt_secret_key_abcdef1234567890_secure';
const TEST_ISSUER = 'https://api.amal.et';
const TEST_AUDIENCE = 'amal-platform';
const TEST_GOOGLE_CLIENT_ID = '1016904317839-amal-test.apps.googleusercontent.com';
function testConfig(overrides = {}) {
    return loadConfig({
        NODE_ENV: 'test',
        LOG_LEVEL: 'silent',
        JWT_ACCESS_SECRET: TEST_JWT_SECRET,
        JWT_ISSUER: TEST_ISSUER,
        JWT_AUDIENCE: TEST_AUDIENCE,
        JWT_TTL_SECONDS: '900',
        GOOGLE_CLIENT_ID: TEST_GOOGLE_CLIENT_ID,
        CORS_ALLOWED_ORIGINS: 'https://amal.et,http://localhost:5173',
        ...overrides,
    });
}
function makeQueryResult(rows, rowCount = rows.length) {
    return {
        command: 'SELECT',
        oid: 0,
        fields: [],
        rowCount,
        rows,
    };
}
function signRs256Jwt(header, payload, privateKeyPem) {
    const headerB64 = Buffer.from(JSON.stringify(header)).toString('base64url');
    const payloadB64 = Buffer.from(JSON.stringify(payload)).toString('base64url');
    const signingInput = `${headerB64}.${payloadB64}`;
    const signer = crypto.createSign('RSA-SHA256');
    signer.update(signingInput);
    signer.end();
    const signatureB64 = signer.sign(privateKeyPem).toString('base64url');
    return `${signingInput}.${signatureB64}`;
}
function createMockGoogleClientFactory(certsProvider) {
    let callCount = 0;
    return (clientId) => {
        const client = new OAuth2Client({ clientId });
        const mockRequest = async (opts) => {
            callCount += 1;
            const certs = await certsProvider(callCount);
            return {
                config: opts ?? {},
                data: certs,
                headers: new Headers({ 'cache-control': 'public, max-age=3600' }),
                status: 200,
                statusText: 'OK',
                request: { responseURL: String(opts?.url ?? '') },
            };
        };
        client.transporter.request = mockRequest;
        return client;
    };
}
test('password hashing with scrypt and verification works securely', async () => {
    const password = 'SecurePassword#2027!';
    const hash = await hashPassword(password);
    assert.ok(hash.includes(':'), 'Hash must contain salt and derived key');
    const { verifyPassword } = await import('../src/security/authVerifier.js');
    assert.equal(await verifyPassword(password, hash), true);
    assert.equal(await verifyPassword('WrongPassword!123', hash), false);
    assert.equal(await verifyPassword(password, 'malformed-without-colon'), false);
    assert.equal(await verifyPassword(password, 'salt:not-hex-zzz'), false);
});
test('JWT validation enforces HS256, typ=JWT, all required claims, timestamp sanity, and no fallback secrets', () => {
    const now = 1_750_000_000;
    const validToken = signJwt({
        sub: '11111111-1111-4111-8111-111111111111',
        email: 'owner@amal.et',
        isPlatformAdmin: false,
        sessionId: '22222222-2222-4222-8222-222222222222',
    }, TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, 900, now);
    const verified = verifyJwtToken(validToken, TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now + 10);
    assert.equal(verified.sub, '11111111-1111-4111-8111-111111111111');
    assert.equal(verified.sessionId, '22222222-2222-4222-8222-222222222222');
    assert.equal(verified.iss, TEST_ISSUER);
    assert.equal(verified.aud, TEST_AUDIENCE);
    assert.equal(verified.iat, now);
    assert.equal(verified.exp, now + 900);
    const signCustom = (hdr, pl) => {
        const h = Buffer.from(JSON.stringify(hdr)).toString('base64url');
        const b = Buffer.from(JSON.stringify(pl)).toString('base64url');
        const s = crypto.createHmac('sha256', TEST_JWT_SECRET).update(`${h}.${b}`).digest('base64url');
        return `${h}.${b}.${s}`;
    };
    const basePayload = {
        sub: '11111111-1111-4111-8111-111111111111',
        email: 'owner@amal.et',
        isPlatformAdmin: false,
        sessionId: '22222222-2222-4222-8222-222222222222',
        iss: TEST_ISSUER,
        aud: TEST_AUDIENCE,
        iat: now,
        exp: now + 900,
    };
    // Wrong / unsupported algorithms
    assert.throws(() => verifyJwtToken(signCustom({ alg: 'none', typ: 'JWT' }, basePayload), TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now), /Only HS256 is permitted/);
    assert.throws(() => verifyJwtToken(signCustom({ alg: 'RS256', typ: 'JWT' }, basePayload), TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now), /Only HS256 is permitted/);
    // Missing or wrong typ header
    assert.throws(() => verifyJwtToken(signCustom({ alg: 'HS256' }, basePayload), TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now), /typ must be JWT/);
    assert.throws(() => verifyJwtToken(signCustom({ alg: 'HS256', typ: 'JWS' }, basePayload), TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now), /typ must be JWT/);
    // Missing mandatory claims
    for (const missingField of ['sub', 'sessionId', 'email', 'isPlatformAdmin', 'iss', 'aud', 'iat', 'exp']) {
        const copy = { ...basePayload };
        delete copy[missingField];
        assert.throws(() => verifyJwtToken(signCustom({ alg: 'HS256', typ: 'JWT' }, copy), TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now), AuthenticationError, `Expected missing claim ${missingField} to be rejected`);
    }
    // Issuer / audience mismatch
    assert.throws(() => verifyJwtToken(validToken, TEST_JWT_SECRET, 'https://wrong.amal.et', TEST_AUDIENCE, now), /Invalid or missing JWT claim: iss/);
    assert.throws(() => verifyJwtToken(validToken, TEST_JWT_SECRET, TEST_ISSUER, 'wrong-aud', now), /Invalid or missing JWT claim: aud/);
    // Expired token (at exp and after exp)
    assert.throws(() => verifyJwtToken(validToken, TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now + 900), /Expired JWT token/);
    assert.throws(() => verifyJwtToken(validToken, TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now + 901), /Expired JWT token/);
    // Future-issued token (iat > now)
    assert.throws(() => verifyJwtToken(signCustom({ alg: 'HS256', typ: 'JWT' }, { ...basePayload, iat: now + 120, exp: now + 1020 }), TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now), /issued in the future/);
    // Invalid timestamp ordering (exp <= iat)
    assert.throws(() => verifyJwtToken(signCustom({ alg: 'HS256', typ: 'JWT' }, { ...basePayload, iat: now, exp: now }), TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, now - 10), /exp must be strictly greater than iat/);
    // Missing secret fails closed
    assert.throws(() => verifyJwtToken(validToken, '', TEST_ISSUER, TEST_AUDIENCE, now), ServiceUnavailableError);
    assert.throws(() => signJwt({ sub: 'u', email: 'a@b.c', isPlatformAdmin: false, sessionId: 's' }, null, TEST_ISSUER, TEST_AUDIENCE, 900), ServiceUnavailableError);
});
test('PostgresAuthVerifier requires non-empty valid SHA-256 token_hash and rejects null, empty, malformed, mismatched, expired, and revoked sessions', async () => {
    const token = signJwt({
        sub: 'user_xyz',
        email: 'chef@kebena.et',
        isPlatformAdmin: false,
        sessionId: 'sess_abc',
    }, TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE, 900);
    const validTokenHash = crypto.createHash('sha256').update(token).digest('hex');
    const runWithSessionRow = async (sessionRow) => {
        const db = {
            isConfigured: () => true,
            async checkHealth() {
                return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
            },
            async query(text) {
                if (text.includes('auth_sessions')) {
                    return sessionRow ? makeQueryResult([sessionRow]) : makeQueryResult([]);
                }
                if (text.includes('users')) {
                    return makeQueryResult([
                        {
                            id: 'user_xyz',
                            email: 'chef@kebena.et',
                            is_platform_admin: false,
                            deleted_at: null,
                        },
                    ]);
                }
                return makeQueryResult([]);
            },
            async withTransaction(fn) {
                return fn({ query: this.query.bind(this) });
            },
            async withTenantTransaction(_p, fn) {
                return fn({ query: this.query.bind(this) });
            },
            async close() { },
        };
        const verifier = new PostgresAuthVerifier(db, TEST_JWT_SECRET, TEST_ISSUER, TEST_AUDIENCE);
        return verifier.verifyBearerToken(token);
    };
    // Valid hash succeeds
    const principal = await runWithSessionRow({
        id: 'sess_abc',
        user_id: 'user_xyz',
        token_hash: validTokenHash,
        revoked_at: null,
        expires_at: new Date(Date.now() + 60_000),
    });
    assert.equal(principal.userId, 'user_xyz');
    // Missing (null) token_hash MUST fail (never bypass)
    await assert.rejects(() => runWithSessionRow({
        id: 'sess_abc',
        user_id: 'user_xyz',
        token_hash: null,
        revoked_at: null,
        expires_at: new Date(Date.now() + 60_000),
    }), /token hash is missing or malformed/);
    // Empty string token_hash MUST fail
    await assert.rejects(() => runWithSessionRow({
        id: 'sess_abc',
        user_id: 'user_xyz',
        token_hash: '',
        revoked_at: null,
        expires_at: new Date(Date.now() + 60_000),
    }), /token hash is missing or malformed/);
    // Malformed token_hash MUST fail
    await assert.rejects(() => runWithSessionRow({
        id: 'sess_abc',
        user_id: 'user_xyz',
        token_hash: 'not-a-sha256-hash',
        revoked_at: null,
        expires_at: new Date(Date.now() + 60_000),
    }), /token hash is missing or malformed/);
    // Incorrect token_hash MUST fail
    await assert.rejects(() => runWithSessionRow({
        id: 'sess_abc',
        user_id: 'user_xyz',
        token_hash: 'a'.repeat(64),
        revoked_at: null,
        expires_at: new Date(Date.now() + 60_000),
    }), /hash mismatch/);
    // Revoked session MUST fail
    await assert.rejects(() => runWithSessionRow({
        id: 'sess_abc',
        user_id: 'user_xyz',
        token_hash: validTokenHash,
        revoked_at: new Date(),
        expires_at: new Date(Date.now() + 60_000),
    }), /expired or revoked/);
    // Expired session MUST fail
    await assert.rejects(() => runWithSessionRow({
        id: 'sess_abc',
        user_id: 'user_xyz',
        token_hash: validTokenHash,
        revoked_at: null,
        expires_at: new Date(Date.now() - 1000),
    }), /expired or revoked/);
});
test('verifyGoogleIdToken performs cryptographic RS256 verification via google-auth-library, checks email_verified, handles key rotation, and fails closed', async () => {
    const keyPair1 = crypto.generateKeyPairSync('rsa', {
        modulusLength: 2048,
        publicKeyEncoding: { type: 'spki', format: 'pem' },
        privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
    });
    const keyPair2 = crypto.generateKeyPairSync('rsa', {
        modulusLength: 2048,
        publicKeyEncoding: { type: 'spki', format: 'pem' },
        privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
    });
    const attackerKey = crypto.generateKeyPairSync('rsa', {
        modulusLength: 2048,
        publicKeyEncoding: { type: 'spki', format: 'pem' },
        privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
    });
    const now = Math.floor(Date.now() / 1000);
    const validClaims = {
        iss: 'https://accounts.google.com',
        aud: TEST_GOOGLE_CLIENT_ID,
        sub: 'google-sub-12345',
        email: 'owner@kebena.et',
        email_verified: true,
        name: 'Abebe Kebede',
        iat: now - 30,
        exp: now + 3600,
    };
    const singleKeyFactory = createMockGoogleClientFactory(async () => ({
        'kid-1': keyPair1.publicKey,
    }));
    // 1. Valid cryptographically signed Google ID token succeeds
    const validToken = signRs256Jwt({ alg: 'RS256', typ: 'JWT', kid: 'kid-1' }, validClaims, keyPair1.privateKey);
    const identity = await verifyGoogleIdToken(validToken, TEST_GOOGLE_CLIENT_ID, {
        clientFactory: singleKeyFactory,
    });
    assert.equal(identity.sub, 'google-sub-12345');
    assert.equal(identity.email, 'owner@kebena.et');
    assert.equal(identity.emailVerified, true);
    assert.equal(identity.name, 'Abebe Kebede');
    // 2. Forged signature (signed by attacker's RSA key for trusted kid-1) MUST be rejected
    const forgedToken = signRs256Jwt({ alg: 'RS256', typ: 'JWT', kid: 'kid-1' }, validClaims, attackerKey.privateKey);
    await assert.rejects(() => verifyGoogleIdToken(forgedToken, TEST_GOOGLE_CLIENT_ID, { clientFactory: singleKeyFactory }), AuthenticationError);
    // 3. Modified payload after signing MUST be rejected
    const parts = validToken.split('.');
    const tamperedPayloadB64 = Buffer.from(JSON.stringify({ ...validClaims, sub: 'attacker-sub' })).toString('base64url');
    const modifiedToken = `${parts[0]}.${tamperedPayloadB64}.${parts[2]}`;
    await assert.rejects(() => verifyGoogleIdToken(modifiedToken, TEST_GOOGLE_CLIENT_ID, { clientFactory: singleKeyFactory }), AuthenticationError);
    // 4. Expired Google token (even within 5-min OAuth2Client skew OR well past expiry) MUST be rejected
    const expiredToken = signRs256Jwt({ alg: 'RS256', typ: 'JWT', kid: 'kid-1' }, { ...validClaims, iat: now - 7200, exp: now - 30 }, keyPair1.privateKey);
    await assert.rejects(() => verifyGoogleIdToken(expiredToken, TEST_GOOGLE_CLIENT_ID, { clientFactory: singleKeyFactory }), AuthenticationError);
    // 5. Wrong audience MUST be rejected
    const wrongAudToken = signRs256Jwt({ alg: 'RS256', typ: 'JWT', kid: 'kid-1' }, { ...validClaims, aud: 'other-client-id.apps.googleusercontent.com' }, keyPair1.privateKey);
    await assert.rejects(() => verifyGoogleIdToken(wrongAudToken, TEST_GOOGLE_CLIENT_ID, { clientFactory: singleKeyFactory }), AuthenticationError);
    // 6. Wrong issuer MUST be rejected
    const wrongIssToken = signRs256Jwt({ alg: 'RS256', typ: 'JWT', kid: 'kid-1' }, { ...validClaims, iss: 'https://evil.example.com' }, keyPair1.privateKey);
    await assert.rejects(() => verifyGoogleIdToken(wrongIssToken, TEST_GOOGLE_CLIENT_ID, { clientFactory: singleKeyFactory }), AuthenticationError);
    // 7. Unverified email MUST be rejected
    const unverifiedEmailToken = signRs256Jwt({ alg: 'RS256', typ: 'JWT', kid: 'kid-1' }, { ...validClaims, email_verified: false }, keyPair1.privateKey);
    await assert.rejects(() => verifyGoogleIdToken(unverifiedEmailToken, TEST_GOOGLE_CLIENT_ID, { clientFactory: singleKeyFactory }), /not verified/);
    // 8. Key rotation: first fetch only knows kid-1; second fetch (refresh) returns kid-2 -> succeeds
    const rotatingFactory = createMockGoogleClientFactory(async (callIndex) => callIndex === 1 ? { 'kid-1': keyPair1.publicKey } : { 'kid-1': keyPair1.publicKey, 'kid-2': keyPair2.publicKey });
    const rotatedToken = signRs256Jwt({ alg: 'RS256', typ: 'JWT', kid: 'kid-2' }, validClaims, keyPair2.privateKey);
    const rotatedIdentity = await verifyGoogleIdToken(rotatedToken, TEST_GOOGLE_CLIENT_ID, {
        clientFactory: rotatingFactory,
    });
    assert.equal(rotatedIdentity.sub, 'google-sub-12345');
    // 9. Missing GOOGLE_CLIENT_ID fails closed with ServiceUnavailableError
    await assert.rejects(() => verifyGoogleIdToken(validToken, '', { clientFactory: singleKeyFactory }), ServiceUnavailableError);
    // 10. Cert retrieval failure fails closed with ServiceUnavailableError
    const failingCertsFactory = createMockGoogleClientFactory(async () => {
        throw new Error('Failed to retrieve verification certificates: ECONNREFUSED');
    });
    await assert.rejects(() => verifyGoogleIdToken(validToken, TEST_GOOGLE_CLIENT_ID, { clientFactory: failingCertsFactory }), ServiceUnavailableError);
});
test('password reset fails safely when email delivery is unconfigured, and enforces atomic single-use + session revocation when configured', async () => {
    // Part A: Unconfigured email delivery MUST fail safely with 503 without querying DB or leaking account existence
    let dbQueried = false;
    const untouchedDb = {
        isConfigured: () => true,
        async checkHealth() {
            return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
        },
        async query() {
            dbQueried = true;
            return makeQueryResult([]);
        },
        async withTransaction(fn) {
            return fn({ query: this.query.bind(this) });
        },
        async withTenantTransaction(_p, fn) {
            return fn({ query: this.query.bind(this) });
        },
        async close() { },
    };
    const { app: unconfiguredApp } = buildApp({
        config: testConfig(),
        db: untouchedDb,
        enableFastifyLogger: false,
    });
    try {
        const reqRes = await unconfiguredApp.inject({
            method: 'POST',
            url: '/api/v1/auth/password-reset/request',
            payload: { email: 'owner@kebena.et' },
        });
        assert.equal(reqRes.statusCode, 503);
        assert.equal(reqRes.json().error.code, 'SERVICE_UNAVAILABLE');
        assert.equal(dbQueried, false, 'Must not probe user table when email provider is unconfigured');
    }
    finally {
        await unconfiguredApp.close();
    }
    // Part B: Configured email delivery -> atomic single-use confirm + revokes all user sessions
    const deliveredEmails = [];
    const emailService = {
        isConfigured: () => true,
        async sendPasswordResetEmail(payload) {
            deliveredEmails.push(payload);
        },
    };
    const resetState = {
        storedResetTokenHash: null,
        resetUsedAt: null,
        sessionsRevokedForUser: null,
        updatedPasswordHash: null,
    };
    const mockDb = {
        isConfigured: () => true,
        async checkHealth() {
            return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
        },
        async query(text, params) {
            if (text.includes('FROM public.users WHERE email')) {
                if (params?.[0] === 'owner@kebena.et') {
                    return makeQueryResult([{ id: 'user_1', email: 'owner@kebena.et' }]);
                }
                return makeQueryResult([]);
            }
            if (text.includes('INSERT INTO public.password_reset_tokens')) {
                resetState.storedResetTokenHash = String(params?.[1]);
                resetState.resetUsedAt = null;
                return makeQueryResult([]);
            }
            if (text.includes('UPDATE public.password_reset_tokens') && text.includes('RETURNING id, user_id')) {
                const presentedHash = String(params?.[0]);
                if (resetState.storedResetTokenHash && presentedHash === resetState.storedResetTokenHash && resetState.resetUsedAt === null) {
                    resetState.resetUsedAt = new Date();
                    return makeQueryResult([{ id: 'prt_1', user_id: 'user_1' }]);
                }
                return makeQueryResult([]);
            }
            if (text.includes('UPDATE public.users SET password_hash')) {
                resetState.updatedPasswordHash = String(params?.[0]);
                return makeQueryResult([{ id: 'user_1', email: 'owner@kebena.et' }]);
            }
            if (text.includes('UPDATE public.auth_sessions SET revoked_at')) {
                resetState.sessionsRevokedForUser = String(params?.[0]);
                return makeQueryResult([]);
            }
            return makeQueryResult([]);
        },
        async withTransaction(fn) {
            const client = { query: this.query.bind(this) };
            return fn(client);
        },
        async withTenantTransaction(_p, fn) {
            return fn({ query: this.query.bind(this) });
        },
        async close() { },
    };
    const { app } = buildApp({
        config: testConfig(),
        db: mockDb,
        emailDeliveryService: emailService,
        enableFastifyLogger: false,
    });
    try {
        // Request for existing account and non-existent account yield identical non-enumerating 200 responses
        const existingRes = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/password-reset/request',
            payload: { email: 'owner@kebena.et' },
        });
        const missingRes = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/password-reset/request',
            payload: { email: 'nobody@kebena.et' },
        });
        assert.equal(existingRes.statusCode, 200);
        assert.equal(missingRes.statusCode, 200);
        assert.deepEqual(existingRes.json(), missingRes.json());
        assert.equal(deliveredEmails.length, 1);
        const rawResetToken = deliveredEmails[0].resetToken;
        assert.equal(existingRes.body.includes(rawResetToken), false, 'Reset token must never appear in HTTP response');
        assert.equal(resetState.storedResetTokenHash, crypto.createHash('sha256').update(rawResetToken).digest('hex'), 'Only SHA-256 hash may be stored in password_reset_tokens');
        // Confirm succeeds once, updates password, and revokes existing sessions
        const confirm1 = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/password-reset/confirm',
            payload: { token: rawResetToken, newPassword: 'NewSecurePassword#2027' },
        });
        assert.equal(confirm1.statusCode, 200);
        assert.ok(resetState.updatedPasswordHash && resetState.updatedPasswordHash.includes(':'));
        assert.equal(resetState.sessionsRevokedForUser, 'user_1');
        // Second confirmation with the SAME reset token MUST fail (single-use)
        const confirm2 = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/password-reset/confirm',
            payload: { token: rawResetToken, newPassword: 'AnotherPassword#2027' },
        });
        assert.equal(confirm2.statusCode, 400);
    }
    finally {
        await app.close();
    }
});
test('register, login, logout, and missing JWT secret configuration behave fail-closed and transactionally', async () => {
    // 1. Missing JWT_ACCESS_SECRET must fail closed with 503 (never fall back to a dev secret)
    const noSecretConfig = testConfig({ JWT_ACCESS_SECRET: '' });
    const dummyDb = {
        isConfigured: () => true,
        async checkHealth() {
            return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
        },
        async query() {
            return makeQueryResult([]);
        },
        async withTransaction(fn) {
            return fn({ query: this.query.bind(this) });
        },
        async withTenantTransaction(_p, fn) {
            return fn({ query: this.query.bind(this) });
        },
        async close() { },
    };
    const { app: noSecretApp } = buildApp({
        config: noSecretConfig,
        db: dummyDb,
        enableFastifyLogger: false,
    });
    try {
        const loginNoSecret = await noSecretApp.inject({
            method: 'POST',
            url: '/api/v1/auth/login',
            payload: { email: 'owner@amal.et', password: 'Password123!' },
        });
        assert.equal(loginNoSecret.statusCode, 503);
        assert.equal(loginNoSecret.json().error.code, 'SERVICE_UNAVAILABLE');
        const bearerNoSecret = await noSecretApp.inject({
            method: 'POST',
            url: '/api/v1/auth/logout',
            headers: { authorization: 'Bearer a.b.c' },
        });
        assert.equal(bearerNoSecret.statusCode, 503);
    }
    finally {
        await noSecretApp.close();
    }
    // 2. Full register -> protected request -> logout -> rejected revoked token flow
    const sessions = new Map();
    const users = new Map();
    const statefulDb = {
        isConfigured: () => true,
        async checkHealth() {
            return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
        },
        async query(text, params) {
            if (text.includes('SELECT id FROM public.users WHERE email')) {
                const u = users.get(String(params?.[0]));
                return u ? makeQueryResult([{ id: u.id }]) : makeQueryResult([]);
            }
            if (text.includes('INSERT INTO public.users')) {
                const id = '33333333-3333-4333-8333-333333333333';
                const row = {
                    id,
                    email: String(params?.[0]),
                    password_hash: String(params?.[1]),
                    full_name: String(params?.[2]),
                    is_platform_admin: false,
                };
                users.set(row.email, row);
                return makeQueryResult([row]);
            }
            if (text.includes('INSERT INTO public.auth_sessions')) {
                const s = {
                    id: String(params?.[0]),
                    user_id: String(params?.[1]),
                    token_hash: String(params?.[2]),
                    revoked_at: null,
                    expires_at: params?.[3],
                };
                sessions.set(s.id, s);
                return makeQueryResult([]);
            }
            if (text.includes('FROM public.auth_sessions WHERE id = $1')) {
                const s = sessions.get(String(params?.[0]));
                return s && s.user_id === params?.[1] ? makeQueryResult([s]) : makeQueryResult([]);
            }
            if (text.includes('FROM public.users WHERE id = $1')) {
                const found = [...users.values()].find((u) => u.id === params?.[0]);
                return found ? makeQueryResult([{ ...found, deleted_at: null }]) : makeQueryResult([]);
            }
            if (text.includes('UPDATE public.auth_sessions SET revoked_at = now() WHERE id = $1')) {
                const s = sessions.get(String(params?.[0]));
                if (s && s.user_id === params?.[1]) {
                    s.revoked_at = new Date();
                }
                return makeQueryResult([]);
            }
            return makeQueryResult([]);
        },
        async withTransaction(fn) {
            return fn({ query: this.query.bind(this) });
        },
        async withTenantTransaction(_p, fn) {
            return fn({ query: this.query.bind(this) });
        },
        async close() { },
    };
    const { app } = buildApp({
        config: testConfig(),
        db: statefulDb,
        enableFastifyLogger: false,
    });
    try {
        const regRes = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/register',
            payload: {
                email: 'owner@kebena.et',
                password: 'StrongPassword#2027',
                fullName: 'Kebena Owner',
            },
        });
        assert.equal(regRes.statusCode, 200);
        const { accessToken } = regRes.json();
        assert.ok(accessToken);
        // Logout with valid Bearer token succeeds and revokes session
        const logout1 = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/logout',
            headers: { authorization: `Bearer ${accessToken}` },
        });
        assert.equal(logout1.statusCode, 200);
        // Reusing the revoked token MUST fail with 401
        const logout2 = await app.inject({
            method: 'POST',
            url: '/api/v1/auth/logout',
            headers: { authorization: `Bearer ${accessToken}` },
        });
        assert.equal(logout2.statusCode, 401);
    }
    finally {
        await app.close();
    }
});
test('PostgresTenantMembershipResolver resolves active business membership and platform admin fallback', async () => {
    const mockDb = {
        isConfigured: () => true,
        async checkHealth() {
            return { status: 'connected', configured: true, required: false, latencyMs: 1, detail: 'OK' };
        },
        async query(_text, params) {
            assert.deepEqual(params, ['user_admin', 'biz_999']);
            return makeQueryResult([
                {
                    business_id: 'biz_999',
                    organization_id: 'org_111',
                    role_code: 'MANAGER',
                    status: 'ACTIVE',
                },
            ]);
        },
        async withTransaction(fn) {
            return fn({ query: this.query.bind(this) });
        },
        async withTenantTransaction(_p, fn) {
            return fn({ query: this.query.bind(this) });
        },
        async close() { },
    };
    const resolver = new PostgresTenantMembershipResolver(mockDb);
    const ctx = await resolver.resolveActiveMembership({ userId: 'user_admin', email: 'admin@amal.et', isPlatformAdmin: true, sessionId: 's1' }, 'biz_999');
    assert.equal(ctx?.businessId, 'biz_999');
    assert.equal(ctx?.role, 'MANAGER');
});
test('loadConfig requires secure JWT secret in production mode (fail closed)', () => {
    assert.throws(() => {
        testConfig({ NODE_ENV: 'production', JWT_ACCESS_SECRET: 'short' });
    }, /JWT_ACCESS_SECRET of at least 32 characters is strictly required in production/);
});
//# sourceMappingURL=auth.test.js.map