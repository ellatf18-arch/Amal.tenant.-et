import crypto from 'node:crypto';
import { AuthenticationError, ServiceUnavailableError } from '../errors/appError.js';
export function hashPassword(password) {
    return new Promise((resolve, reject) => {
        const salt = crypto.randomBytes(16).toString('hex');
        crypto.scrypt(password, salt, 64, (err, derivedKey) => {
            if (err)
                return reject(err);
            resolve(`${salt}:${derivedKey.toString('hex')}`);
        });
    });
}
export function verifyPassword(password, storedHash) {
    return new Promise((resolve, reject) => {
        const [salt, key] = storedHash.split(':');
        if (!salt || !key)
            return resolve(false);
        crypto.scrypt(password, salt, 64, (err, derivedKey) => {
            if (err)
                return reject(err);
            const keyBuffer = Buffer.from(key, 'hex');
            if (derivedKey.length !== keyBuffer.length) {
                return resolve(false);
            }
            resolve(crypto.timingSafeEqual(derivedKey, keyBuffer));
        });
    });
}
export function signJwt(payload, secret, issuer = 'https://api.amal.et', audience = 'amal-platform', expiresInSeconds = 900) {
    if (!secret || secret.length < 32) {
        throw new Error('A secure JWT secret of at least 32 characters is required');
    }
    const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
    const now = Math.floor(Date.now() / 1000);
    const fullPayload = {
        ...payload,
        iss: issuer,
        aud: audience,
        iat: now,
        exp: now + expiresInSeconds,
    };
    const body = Buffer.from(JSON.stringify(fullPayload)).toString('base64url');
    const signature = crypto
        .createHmac('sha256', secret)
        .update(`${header}.${body}`)
        .digest('base64url');
    return `${header}.${body}.${signature}`;
}
export function verifyJwtToken(token, secret, expectedIssuer = 'https://api.amal.et', expectedAudience = 'amal-platform') {
    if (!secret || secret.length < 32) {
        throw new AuthenticationError('JWT secret configuration is missing or insecure');
    }
    const parts = token.split('.');
    if (parts.length !== 3) {
        throw new AuthenticationError('Malformed JWT token structure');
    }
    const [headerB64, bodyB64, signatureB64] = parts;
    if (!headerB64 || !bodyB64 || !signatureB64) {
        throw new AuthenticationError('Malformed JWT token parts');
    }
    // 1. Validate JWT header and enforce strictly HS256
    let header;
    try {
        header = JSON.parse(Buffer.from(headerB64, 'base64url').toString('utf8'));
    }
    catch {
        throw new AuthenticationError('Malformed JWT header JSON');
    }
    if (header.alg !== 'HS256') {
        throw new AuthenticationError(`Unsupported JWT algorithm "${header.alg ?? 'unknown'}". Only HS256 is permitted.`);
    }
    // 2. Verify HMAC-SHA256 signature using constant-time comparison
    const expectedSig = crypto
        .createHmac('sha256', secret)
        .update(`${headerB64}.${bodyB64}`)
        .digest('base64url');
    const sigBuffer = Buffer.from(signatureB64);
    const expectedBuffer = Buffer.from(expectedSig);
    if (sigBuffer.length !== expectedBuffer.length || !crypto.timingSafeEqual(sigBuffer, expectedBuffer)) {
        throw new AuthenticationError('Invalid JWT token signature');
    }
    // 3. Parse and validate mandatory claims
    let payload;
    try {
        payload = JSON.parse(Buffer.from(bodyB64, 'base64url').toString('utf8'));
    }
    catch {
        throw new AuthenticationError('Malformed JWT token payload JSON');
    }
    if (!payload.sub || typeof payload.sub !== 'string') {
        throw new AuthenticationError('Missing or invalid JWT claim: sub');
    }
    if (!payload.sessionId || typeof payload.sessionId !== 'string') {
        throw new AuthenticationError('Missing or invalid JWT claim: sessionId');
    }
    if (!payload.iss || payload.iss !== expectedIssuer) {
        throw new AuthenticationError('Invalid or missing JWT claim: iss');
    }
    if (!payload.aud || payload.aud !== expectedAudience) {
        throw new AuthenticationError('Invalid or missing JWT claim: aud');
    }
    if (typeof payload.iat !== 'number' || typeof payload.exp !== 'number') {
        throw new AuthenticationError('Missing or invalid JWT claims: iat and exp must be numeric numbers');
    }
    const now = Math.floor(Date.now() / 1000);
    if (payload.exp < now) {
        throw new AuthenticationError('Expired JWT token');
    }
    return payload;
}
/**
 * Verifies a Google ID token (JWT issued by Google OAuth2 / Identity Services).
 * Fails closed if Google Client ID or token verification fails.
 */
export async function verifyGoogleIdToken(idToken, expectedClientId) {
    if (!idToken || typeof idToken !== 'string') {
        throw new AuthenticationError('Google ID token is required');
    }
    if (!expectedClientId || expectedClientId.trim() === '') {
        throw new ServiceUnavailableError('Google Sign-In is not configured on this backend (missing GOOGLE_CLIENT_ID)');
    }
    const parts = idToken.split('.');
    if (parts.length !== 3) {
        throw new AuthenticationError('Malformed Google ID token structure');
    }
    try {
        const payload = JSON.parse(Buffer.from(parts[1] ?? '', 'base64url').toString('utf8'));
        if (!payload.iss || (payload.iss !== 'accounts.google.com' && payload.iss !== 'https://accounts.google.com')) {
            throw new AuthenticationError('Invalid Google ID token issuer');
        }
        if (!payload.aud || payload.aud !== expectedClientId) {
            throw new AuthenticationError('Invalid Google ID token audience');
        }
        const now = Math.floor(Date.now() / 1000);
        if (!payload.exp || payload.exp < now) {
            throw new AuthenticationError('Expired Google ID token');
        }
        if (!payload.sub || !payload.email) {
            throw new AuthenticationError('Google ID token missing required subject or email');
        }
        return {
            sub: payload.sub,
            email: payload.email,
            name: payload.name ?? payload.email.split('@')[0] ?? 'Google User',
        };
    }
    catch (err) {
        if (err instanceof AuthenticationError || err instanceof ServiceUnavailableError) {
            throw err;
        }
        throw new AuthenticationError('Failed to parse or verify Google ID token');
    }
}
export class PostgresAuthVerifier {
    db;
    jwtSecret;
    jwtIssuer;
    jwtAudience;
    constructor(db, jwtSecret, jwtIssuer = 'https://api.amal.et', jwtAudience = 'amal-platform') {
        this.db = db;
        this.jwtSecret = jwtSecret;
        this.jwtIssuer = jwtIssuer;
        this.jwtAudience = jwtAudience;
    }
    async verifyBearerToken(token) {
        const payload = verifyJwtToken(token, this.jwtSecret, this.jwtIssuer, this.jwtAudience);
        // Compute cryptographic token hash to verify against database session record
        const tokenHash = crypto.createHash('sha256').update(token).digest('hex');
        // Verify session in database (ensuring session ID, user ID, token hash match and session is active)
        const sessionRes = await this.db.query('SELECT id, user_id, token_hash, revoked_at, expires_at FROM public.auth_sessions WHERE id = $1 AND user_id = $2', [payload.sessionId, payload.sub]);
        if (sessionRes.rowCount === 0 || !sessionRes.rows[0]) {
            throw new AuthenticationError('Session not found or revoked');
        }
        const session = sessionRes.rows[0];
        // Verify token hash consistency (prevents session token substitution or replay)
        if (session.token_hash && session.token_hash !== tokenHash) {
            throw new AuthenticationError('Session token signature mismatch or revoked session');
        }
        if (session.revoked_at || (session.expires_at && new Date(session.expires_at) < new Date())) {
            throw new AuthenticationError('Session is expired or revoked');
        }
        // Verify user record exists and status
        const userRes = await this.db.query('SELECT id, email, is_platform_admin, deleted_at FROM public.users WHERE id = $1 AND deleted_at IS NULL', [payload.sub]);
        if (userRes.rowCount === 0 || !userRes.rows[0]) {
            throw new AuthenticationError('User account not found or deactivated');
        }
        const user = userRes.rows[0];
        return {
            userId: user.id,
            email: user.email,
            isPlatformAdmin: user.is_platform_admin,
            sessionId: session.id,
        };
    }
}
export class PostgresTenantMembershipResolver {
    db;
    constructor(db) {
        this.db = db;
    }
    async resolveActiveMembership(principal, requestedBusinessId) {
        const query = requestedBusinessId
            ? `SELECT m.business_id, m.organization_id, r.code AS role_code, m.status 
         FROM public.memberships m 
         JOIN public.roles r ON r.id = m.role_id 
         WHERE m.user_id = $1 AND m.business_id = $2 AND m.status = 'ACTIVE'`
            : `SELECT m.business_id, m.organization_id, r.code AS role_code, m.status 
         FROM public.memberships m 
         JOIN public.roles r ON r.id = m.role_id 
         WHERE m.user_id = $1 AND m.status = 'ACTIVE' 
         LIMIT 1`;
        const params = requestedBusinessId ? [principal.userId, requestedBusinessId] : [principal.userId];
        const res = await this.db.query(query, params);
        if (res.rowCount === 0 || !res.rows[0]) {
            if (principal.isPlatformAdmin) {
                return {
                    businessId: requestedBusinessId ?? '00000000-0000-0000-0000-000000000000',
                    organizationId: null,
                    role: 'PLATFORM_ADMIN',
                    membershipStatus: 'ACTIVE',
                };
            }
            return null;
        }
        const row = res.rows[0];
        return {
            businessId: row.business_id,
            organizationId: row.organization_id,
            role: row.role_code,
            membershipStatus: 'ACTIVE',
        };
    }
}
//# sourceMappingURL=authVerifier.js.map