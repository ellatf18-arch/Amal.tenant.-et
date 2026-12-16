import crypto from 'node:crypto';
import type { DatabasePool } from '../db/pool.js';
import { AuthenticationError, ForbiddenError, ServiceUnavailableError } from '../errors/appError.js';
import type { AuthenticatedPrincipal, AuthTokenVerifier, MemberRole, TenantContext, TenantMembershipResolver } from './authContext.js';

export interface JwtPayload {
  sub: string; // userId
  email: string;
  isPlatformAdmin: boolean;
  sessionId: string;
  iss: string;
  aud: string;
  exp: number;
  iat: number;
}

export function hashPassword(password: string): Promise<string> {
  return new Promise((resolve, reject) => {
    const salt = crypto.randomBytes(16).toString('hex');
    crypto.scrypt(password, salt, 64, (err, derivedKey) => {
      if (err) return reject(err);
      resolve(`${salt}:${derivedKey.toString('hex')}`);
    });
  });
}

export function verifyPassword(password: string, storedHash: string): Promise<boolean> {
  return new Promise((resolve, reject) => {
    const [salt, key] = storedHash.split(':');
    if (!salt || !key) return resolve(false);
    crypto.scrypt(password, salt, 64, (err, derivedKey) => {
      if (err) return reject(err);
      const keyBuffer = Buffer.from(key, 'hex');
      if (derivedKey.length !== keyBuffer.length) {
        return resolve(false);
      }
      resolve(crypto.timingSafeEqual(derivedKey, keyBuffer));
    });
  });
}

export function signJwt(
  payload: Omit<JwtPayload, 'iss' | 'aud' | 'iat' | 'exp'>,
  secret: string,
  issuer = 'https://api.amal.et',
  audience = 'amal-platform',
  expiresInSeconds = 900,
): string {
  if (!secret || secret.length < 32) {
    throw new Error('A secure JWT secret of at least 32 characters is required');
  }
  const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
  const now = Math.floor(Date.now() / 1000);
  const fullPayload: JwtPayload = {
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

export function verifyJwtToken(
  token: string,
  secret: string,
  expectedIssuer = 'https://api.amal.et',
  expectedAudience = 'amal-platform',
): JwtPayload {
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
  let header: { alg?: string; typ?: string };
  try {
    header = JSON.parse(Buffer.from(headerB64, 'base64url').toString('utf8')) as { alg?: string; typ?: string };
  } catch {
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
  let payload: JwtPayload;
  try {
    payload = JSON.parse(Buffer.from(bodyB64, 'base64url').toString('utf8')) as JwtPayload;
  } catch {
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
  if (typeof payload.email !== 'string' || payload.email.length === 0) {
    throw new AuthenticationError('Missing or invalid JWT claim: email');
  }
  if (typeof payload.isPlatformAdmin !== 'boolean') {
    throw new AuthenticationError('Missing or invalid JWT claim: isPlatformAdmin');
  }
  if (typeof payload.iat !== 'number' || !Number.isFinite(payload.iat) ||
      typeof payload.exp !== 'number' || !Number.isFinite(payload.exp)) {
    throw new AuthenticationError('Missing or invalid JWT claims: iat and exp must be finite numbers');
  }

  const now = Math.floor(Date.now() / 1000);
  const clockSkewSeconds = 30;
  if (payload.iat > now + clockSkewSeconds || payload.exp <= now - clockSkewSeconds || payload.exp <= payload.iat) {
    throw new AuthenticationError('JWT token issue time or expiration is invalid');
  }

  return payload;
}

/**
 * Verifies a Google ID token (JWT issued by Google OAuth2 / Identity Services).
 * Fails closed if Google Client ID or token verification fails.
 */
interface GoogleJwk {
  kid: string;
  kty: string;
  alg?: string;
  use?: string;
  n: string;
  e: string;
}

interface GoogleJwksResponse {
  keys: GoogleJwk[];
}

let googleJwksCache: { keys: GoogleJwk[]; expiresAt: number } | null = null;

async function getGoogleSigningKeys(forceRefresh = false): Promise<GoogleJwk[]> {
  const now = Date.now();
  if (!forceRefresh && googleJwksCache && googleJwksCache.expiresAt > now) {
    return googleJwksCache.keys;
  }

  let response: Response;
  try {
    response = await fetch('https://www.googleapis.com/oauth2/v3/certs', {
      method: 'GET',
      headers: { accept: 'application/json' },
      signal: AbortSignal.timeout(5_000),
    });
  } catch {
    throw new ServiceUnavailableError('Google token verification service is temporarily unavailable');
  }

  if (!response.ok) {
    throw new ServiceUnavailableError('Google signing keys could not be retrieved');
  }

  let body: GoogleJwksResponse;
  try {
    body = await response.json() as GoogleJwksResponse;
  } catch {
    throw new ServiceUnavailableError('Google signing keys response was invalid');
  }

  if (!Array.isArray(body.keys) || body.keys.length === 0) {
    throw new ServiceUnavailableError('Google signing keys response contained no keys');
  }

  const cacheControl = response.headers.get('cache-control') ?? '';
  const maxAgeMatch = /max-age=(\d+)/i.exec(cacheControl);
  const maxAgeSeconds = maxAgeMatch?.[1] ? Number(maxAgeMatch[1]) : 300;
  const ttlMs = Math.min(Math.max(maxAgeSeconds, 60), 3_600) * 1_000;
  googleJwksCache = { keys: body.keys, expiresAt: now + ttlMs };
  return body.keys;
}

/**
 * Verifies Google's ID token signature and OIDC claims against Google's rotating JWKS.
 * Never trust decoded JWT claims until the RS256 signature has been verified.
 */
export async function verifyGoogleIdToken(
  idToken: string,
  expectedClientId?: string,
): Promise<{ sub: string; email: string; name: string }> {
  if (!idToken || typeof idToken !== 'string') {
    throw new AuthenticationError('Google ID token is required');
  }
  if (!expectedClientId || expectedClientId.trim() === '') {
    throw new ServiceUnavailableError('Google Sign-In is not configured on this backend (missing GOOGLE_CLIENT_ID)');
  }

  const parts = idToken.split('.');
  if (parts.length !== 3 || !parts[0] || !parts[1] || !parts[2]) {
    throw new AuthenticationError('Malformed Google ID token structure');
  }

  let header: { alg?: string; kid?: string; typ?: string };
  let payload: {
    iss?: string;
    aud?: string | string[];
    azp?: string;
    exp?: number;
    iat?: number;
    sub?: string;
    email?: string;
    email_verified?: boolean;
    name?: string;
  };

  try {
    header = JSON.parse(Buffer.from(parts[0], 'base64url').toString('utf8')) as typeof header;
    payload = JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8')) as typeof payload;
  } catch {
    throw new AuthenticationError('Malformed Google ID token JSON');
  }

  if (header.alg !== 'RS256' || !header.kid) {
    throw new AuthenticationError('Unsupported Google ID token signing algorithm or missing key identifier');
  }

  let keys = await getGoogleSigningKeys();
  let jwk = keys.find((key) => key.kid === header.kid && key.kty === 'RSA' && (!key.use || key.use === 'sig') && (!key.alg || key.alg === 'RS256'));
  if (!jwk) {
    // Google may rotate signing keys before the cached JWKS expires. Refresh once
    // before rejecting an otherwise well-formed token with an unfamiliar kid.
    googleJwksCache = null;
    keys = await getGoogleSigningKeys(true);
    jwk = keys.find((key) => key.kid === header.kid && key.kty === 'RSA' && (!key.use || key.use === 'sig') && (!key.alg || key.alg === 'RS256'));
  }
  if (!jwk) {
    throw new AuthenticationError('Google ID token signing key is unknown');
  }

  let signatureValid = false;
  try {
    const publicKey = crypto.createPublicKey({
      key: { kty: jwk.kty, n: jwk.n, e: jwk.e } as import('node:crypto').JsonWebKey,
      format: 'jwk',
    });
    signatureValid = crypto.verify(
      'RSA-SHA256',
      Buffer.from(`${parts[0]}.${parts[1]}`, 'utf8'),
      publicKey,
      Buffer.from(parts[2], 'base64url'),
    );
  } catch {
    throw new AuthenticationError('Google ID token signature could not be verified');
  }

  if (!signatureValid) {
    throw new AuthenticationError('Invalid Google ID token signature');
  }

  const acceptedIssuers = new Set(['accounts.google.com', 'https://accounts.google.com']);
  if (!payload.iss || !acceptedIssuers.has(payload.iss)) {
    throw new AuthenticationError('Invalid Google ID token issuer');
  }

  const audiences = Array.isArray(payload.aud) ? payload.aud : [payload.aud];
  if (!audiences.includes(expectedClientId)) {
    throw new AuthenticationError('Invalid Google ID token audience');
  }
  if (audiences.length > 1 && payload.azp !== expectedClientId) {
    throw new AuthenticationError('Invalid Google ID token authorized party');
  }
  if (payload.azp && payload.azp !== expectedClientId) {
    throw new AuthenticationError('Invalid Google ID token authorized party');
  }

  const now = Math.floor(Date.now() / 1000);
  const clockSkewSeconds = 60;
  if (typeof payload.exp !== 'number' || payload.exp <= now - clockSkewSeconds) {
    throw new AuthenticationError('Expired or invalid Google ID token');
  }
  if (typeof payload.iat !== 'number' || payload.iat > now + clockSkewSeconds || payload.iat > payload.exp) {
    throw new AuthenticationError('Invalid Google ID token issue time');
  }
  if (!payload.sub || typeof payload.sub !== 'string' || !payload.email || typeof payload.email !== 'string') {
    throw new AuthenticationError('Google ID token missing required subject or email');
  }
  if (payload.email_verified !== true) {
    throw new AuthenticationError('Google account email is not verified');
  }

  return {
    sub: payload.sub,
    email: payload.email,
    name: payload.name ?? payload.email.split('@')[0] ?? 'Google User',
  };
}

export class PostgresAuthVerifier implements AuthTokenVerifier {
  constructor(
    private readonly db: DatabasePool,
    private readonly jwtSecret: string,
    private readonly jwtIssuer = 'https://api.amal.et',
    private readonly jwtAudience = 'amal-platform',
  ) {}

  async verifyBearerToken(token: string): Promise<AuthenticatedPrincipal> {
    const payload = verifyJwtToken(token, this.jwtSecret, this.jwtIssuer, this.jwtAudience);

    // Verify the session and live user record inside a transaction whose
    // RLS identity is set from the already signature-verified JWT subject.
    const tokenHash = crypto.createHash('sha256').update(token).digest('hex');

    return this.db.withUserTransaction(payload.sub, async (client) => {
      const sessionRes = await client.query<{
        id: string;
        user_id: string;
        token_hash: string;
        revoked_at: Date | null;
        expires_at: Date;
      }>(
        'SELECT id, user_id, token_hash, revoked_at, expires_at FROM public.auth_sessions WHERE id = $1 AND user_id = $2',
        [payload.sessionId, payload.sub],
      );

      if (sessionRes.rowCount === 0 || !sessionRes.rows[0]) {
        throw new AuthenticationError('Session not found or revoked');
      }

      const session = sessionRes.rows[0];
      if (typeof session.token_hash !== 'string' || session.token_hash.length === 0 || session.token_hash !== tokenHash) {
        throw new AuthenticationError('Session token hash is missing or does not match');
      }
      if (session.revoked_at || (session.expires_at && new Date(session.expires_at) < new Date())) {
        throw new AuthenticationError('Session is expired or revoked');
      }

      const userRes = await client.query<{
        id: string;
        email: string;
        is_platform_admin: boolean;
        deleted_at: Date | null;
      }>(
        'SELECT id, email, is_platform_admin, deleted_at FROM public.users WHERE id = $1 AND deleted_at IS NULL',
        [payload.sub],
      );

      if (userRes.rowCount === 0 || !userRes.rows[0]) {
        throw new AuthenticationError('User account not found or deactivated');
      }

      const user = userRes.rows[0];
      if (payload.isPlatformAdmin !== user.is_platform_admin) {
        throw new AuthenticationError('Platform-admin token claim is stale or invalid');
      }

      return {
        userId: user.id,
        email: user.email,
        isPlatformAdmin: user.is_platform_admin,
        sessionId: session.id,
      };
    });
  }
}

export class PostgresTenantMembershipResolver implements TenantMembershipResolver {
  constructor(private readonly db: DatabasePool) {}

  async resolveActiveMembership(
    principal: AuthenticatedPrincipal,
    requestedBusinessId?: string,
  ): Promise<TenantContext | null> {
    // Platform-admin identity was already verified against the live users table
    // during token verification. Do not accidentally downgrade it to a tenant role.
    if (principal.isPlatformAdmin && !requestedBusinessId) {
      return {
        businessId: '00000000-0000-0000-0000-000000000000',
        organizationId: null,
        role: 'PLATFORM_ADMIN',
        membershipStatus: 'ACTIVE',
      };
    }

    const query = requestedBusinessId
      ? `SELECT m.business_id, m.organization_id, r.code AS role_code, m.status
         FROM public.memberships m
         JOIN public.roles r ON r.id = m.role_id
         WHERE m.user_id = $1 AND m.business_id = $2 AND m.status = 'ACTIVE'`
      : `SELECT m.business_id, m.organization_id, r.code AS role_code, m.status
         FROM public.memberships m
         JOIN public.roles r ON r.id = m.role_id
         WHERE m.user_id = $1 AND m.status = 'ACTIVE'
         ORDER BY m.business_id
         LIMIT 2`;

    const params = requestedBusinessId ? [principal.userId, requestedBusinessId] : [principal.userId];
    return this.db.withUserTransaction(principal.userId, async (client) => {
      const res = await client.query<{
        business_id: string;
        organization_id: string | null;
        role_code: string;
        status: string;
      }>(query, params);

      // Never choose an arbitrary tenant. A user with several active memberships
      // must select one explicitly using X-AMAL-BUSINESS-ID; that ID is still
      // checked against the user's ACTIVE membership by the query above.
      if (!requestedBusinessId && res.rows.length > 1) {
        throw new ForbiddenError('Business selection required. Send X-AMAL-BUSINESS-ID for an active business workspace.');
      }

      if (res.rows.length === 0 || !res.rows[0]) {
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
        role: row.role_code as MemberRole,
        membershipStatus: 'ACTIVE',
      };
    });
  }
}
