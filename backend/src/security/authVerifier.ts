import crypto from 'node:crypto';
import { OAuth2Client } from 'google-auth-library';
import type { DatabasePool } from '../db/pool.js';
import { AuthenticationError, ServiceUnavailableError } from '../errors/appError.js';
import type {
  AuthenticatedPrincipal,
  AuthTokenVerifier,
  MemberRole,
  TenantContext,
  TenantMembershipResolver,
} from './authContext.js';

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

export interface VerifiedGoogleIdentity {
  sub: string;
  email: string;
  emailVerified: true;
  name: string;
}

export type GoogleOAuth2ClientFactory = (clientId: string) => OAuth2Client;

const BASE64URL_REGEX = /^[A-Za-z0-9_-]+$/;
const SHA256_HEX_REGEX = /^[a-f0-9]{64}$/i;
const GOOGLE_ISSUERS = new Set(['accounts.google.com', 'https://accounts.google.com']);

const googleClientCache = new Map<string, OAuth2Client>();

function getGoogleOAuthClient(clientId: string, factory?: GoogleOAuth2ClientFactory, forceRefresh = false): OAuth2Client {
  if (factory) {
    return factory(clientId);
  }
  if (forceRefresh || !googleClientCache.has(clientId)) {
    const client = new OAuth2Client({ clientId });
    googleClientCache.set(clientId, client);
    return client;
  }
  return googleClientCache.get(clientId)!;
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
    if (!salt || !key || !/^[a-f0-9]+$/i.test(key)) return resolve(false);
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
  secret: string | null | undefined,
  issuer: string,
  audience: string,
  expiresInSeconds: number,
  nowSeconds = Math.floor(Date.now() / 1000),
): string {
  if (!secret || secret.length < 32) {
    throw new ServiceUnavailableError('JWT signing secret is not configured');
  }
  if (!issuer || issuer.trim() === '' || !audience || audience.trim() === '') {
    throw new ServiceUnavailableError('JWT issuer and audience must be configured');
  }
  if (!Number.isFinite(expiresInSeconds) || expiresInSeconds <= 0) {
    throw new Error('JWT TTL must be a positive number of seconds');
  }
  const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
  const iat = Math.floor(nowSeconds);
  const exp = iat + Math.floor(expiresInSeconds);
  const fullPayload: JwtPayload = {
    ...payload,
    iss: issuer,
    aud: audience,
    iat,
    exp,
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
  secret: string | null | undefined,
  expectedIssuer: string,
  expectedAudience: string,
  nowSeconds = Math.floor(Date.now() / 1000),
): JwtPayload {
  if (!secret || secret.length < 32) {
    throw new ServiceUnavailableError('JWT verification secret is not configured');
  }
  if (!token || typeof token !== 'string') {
    throw new AuthenticationError('Missing JWT token');
  }

  const parts = token.split('.');
  if (parts.length !== 3) {
    throw new AuthenticationError('Malformed JWT token structure');
  }
  const [headerB64, bodyB64, signatureB64] = parts;
  if (
    !headerB64 ||
    !bodyB64 ||
    !signatureB64 ||
    !BASE64URL_REGEX.test(headerB64) ||
    !BASE64URL_REGEX.test(bodyB64) ||
    !BASE64URL_REGEX.test(signatureB64)
  ) {
    throw new AuthenticationError('Malformed JWT token encoding');
  }

  // 1. Validate JWT header structure and explicitly enforce alg === HS256 and typ === JWT
  let rawHeader: unknown;
  try {
    rawHeader = JSON.parse(Buffer.from(headerB64, 'base64url').toString('utf8'));
  } catch {
    throw new AuthenticationError('Malformed JWT header JSON');
  }
  if (!rawHeader || typeof rawHeader !== 'object' || Array.isArray(rawHeader)) {
    throw new AuthenticationError('Malformed JWT header object');
  }
  const header = rawHeader as { alg?: unknown; typ?: unknown };

  if (header.alg !== 'HS256') {
    throw new AuthenticationError(
      `Unsupported JWT algorithm "${typeof header.alg === 'string' ? header.alg : 'unknown'}". Only HS256 is permitted.`,
    );
  }
  if (header.typ !== 'JWT') {
    throw new AuthenticationError('Invalid or missing JWT header type (typ must be JWT)');
  }

  // 2. Verify HMAC-SHA256 signature using constant-time comparison
  const expectedSig = crypto
    .createHmac('sha256', secret)
    .update(`${headerB64}.${bodyB64}`)
    .digest('base64url');

  const sigBuffer = Buffer.from(signatureB64, 'utf8');
  const expectedBuffer = Buffer.from(expectedSig, 'utf8');
  if (sigBuffer.length !== expectedBuffer.length || !crypto.timingSafeEqual(sigBuffer, expectedBuffer)) {
    throw new AuthenticationError('Invalid JWT token signature');
  }

  // 3. Parse and strictly validate mandatory claims and timestamp relationships
  let rawPayload: unknown;
  try {
    rawPayload = JSON.parse(Buffer.from(bodyB64, 'base64url').toString('utf8'));
  } catch {
    throw new AuthenticationError('Malformed JWT token payload JSON');
  }
  if (!rawPayload || typeof rawPayload !== 'object' || Array.isArray(rawPayload)) {
    throw new AuthenticationError('Malformed JWT token payload object');
  }

  const payload = rawPayload as Record<string, unknown>;

  if (typeof payload.sub !== 'string' || payload.sub.trim() === '') {
    throw new AuthenticationError('Missing or invalid JWT claim: sub');
  }
  if (typeof payload.sessionId !== 'string' || payload.sessionId.trim() === '') {
    throw new AuthenticationError('Missing or invalid JWT claim: sessionId');
  }
  if (typeof payload.email !== 'string' || payload.email.trim() === '') {
    throw new AuthenticationError('Missing or invalid JWT claim: email');
  }
  if (typeof payload.isPlatformAdmin !== 'boolean') {
    throw new AuthenticationError('Missing or invalid JWT claim: isPlatformAdmin');
  }
  if (typeof payload.iss !== 'string' || payload.iss !== expectedIssuer) {
    throw new AuthenticationError('Invalid or missing JWT claim: iss');
  }
  if (typeof payload.aud !== 'string' || payload.aud !== expectedAudience) {
    throw new AuthenticationError('Invalid or missing JWT claim: aud');
  }
  if (
    typeof payload.iat !== 'number' ||
    !Number.isFinite(payload.iat) ||
    !Number.isInteger(payload.iat) ||
    payload.iat <= 0
  ) {
    throw new AuthenticationError('Missing or invalid JWT claim: iat');
  }
  if (
    typeof payload.exp !== 'number' ||
    !Number.isFinite(payload.exp) ||
    !Number.isInteger(payload.exp) ||
    payload.exp <= 0
  ) {
    throw new AuthenticationError('Missing or invalid JWT claim: exp');
  }
  if (payload.exp <= payload.iat) {
    throw new AuthenticationError('Invalid JWT timestamps: exp must be strictly greater than iat');
  }

  const now = Math.floor(nowSeconds);
  if (payload.iat > now) {
    throw new AuthenticationError('JWT token issued in the future');
  }
  if (payload.exp <= now) {
    throw new AuthenticationError('Expired JWT token');
  }

  return {
    sub: payload.sub,
    sessionId: payload.sessionId,
    email: payload.email,
    isPlatformAdmin: payload.isPlatformAdmin,
    iss: payload.iss,
    aud: payload.aud,
    iat: payload.iat,
    exp: payload.exp,
  };
}

function isCertificateFetchFailure(err: unknown): boolean {
  if (!(err instanceof Error)) return false;
  const msg = err.message;
  const code = (err as NodeJS.ErrnoException).code;
  return (
    msg.includes('Failed to retrieve verification certificates') ||
    code === 'ENOTFOUND' ||
    code === 'ECONNREFUSED' ||
    code === 'ETIMEDOUT' ||
    code === 'EAI_AGAIN'
  );
}

/**
 * Verifies a Google ID token cryptographically against trusted Google public keys
 * using `google-auth-library` (`OAuth2Client.verifyIdToken`).
 * Fails closed on missing configuration, invalid signature, key rotation mismatch,
 * wrong issuer/audience, expiry, missing subject, or unverified email.
 */
export async function verifyGoogleIdToken(
  idToken: string,
  expectedClientId: string | null | undefined,
  options?: {
    clientFactory?: GoogleOAuth2ClientFactory;
    client?: OAuth2Client;
    nowSeconds?: number;
  },
): Promise<VerifiedGoogleIdentity> {
  if (!idToken || typeof idToken !== 'string' || idToken.trim() === '') {
    throw new AuthenticationError('Google ID token is required');
  }
  if (!expectedClientId || expectedClientId.trim() === '') {
    throw new ServiceUnavailableError('Google Sign-In is not configured on this backend (missing GOOGLE_CLIENT_ID)');
  }

  const clientId = expectedClientId.trim();

  const verifyWithClient = async (client: OAuth2Client) => {
    return client.verifyIdToken({
      idToken,
      audience: clientId,
    });
  };

  let ticket;
  try {
    const client = options?.client ?? getGoogleOAuthClient(clientId, options?.clientFactory, false);
    ticket = await verifyWithClient(client);
  } catch (firstErr) {
    if (isCertificateFetchFailure(firstErr)) {
      throw new ServiceUnavailableError('Google identity verification service is temporarily unavailable');
    }

    // Handle Google key rotation: if the cached certificate set lacks the token's `kid`,
    // refresh certificates once via a fresh OAuth2Client instance before rejecting.
    const msg = firstErr instanceof Error ? firstErr.message : '';
    if (msg.includes('No pem found for envelope') && !options?.client) {
      try {
        const refreshedClient = getGoogleOAuthClient(clientId, options?.clientFactory, true);
        ticket = await verifyWithClient(refreshedClient);
      } catch (retryErr) {
        if (isCertificateFetchFailure(retryErr)) {
          throw new ServiceUnavailableError('Google identity verification service is temporarily unavailable');
        }
        throw new AuthenticationError('Google ID token signature or key ID verification failed');
      }
    } else {
      throw new AuthenticationError('Invalid or expired Google ID token');
    }
  }

  const payload = ticket.getPayload();
  if (!payload) {
    throw new AuthenticationError('Google ID token missing verified payload');
  }
  if (!payload.iss || !GOOGLE_ISSUERS.has(payload.iss)) {
    throw new AuthenticationError('Invalid Google ID token issuer');
  }
  if (payload.aud !== clientId) {
    throw new AuthenticationError('Invalid Google ID token audience');
  }
  if (typeof payload.sub !== 'string' || payload.sub.trim() === '') {
    throw new AuthenticationError('Google ID token missing required subject');
  }
  if (typeof payload.email !== 'string' || payload.email.trim() === '') {
    throw new AuthenticationError('Google ID token missing required email');
  }
  if (payload.email_verified !== true) {
    throw new AuthenticationError('Google account email is not verified');
  }

  const now = Math.floor(options?.nowSeconds ?? Date.now() / 1000);
  if (
    typeof payload.iat !== 'number' ||
    typeof payload.exp !== 'number' ||
    !Number.isFinite(payload.iat) ||
    !Number.isFinite(payload.exp) ||
    payload.exp <= payload.iat
  ) {
    throw new AuthenticationError('Invalid Google ID token timestamps');
  }
  if (payload.iat > now + 60) {
    throw new AuthenticationError('Google ID token issued in the future');
  }
  if (payload.exp <= now) {
    throw new AuthenticationError('Expired Google ID token');
  }

  const trimmedName = typeof payload.name === 'string' ? payload.name.trim() : '';
  return {
    sub: payload.sub,
    email: payload.email,
    emailVerified: true,
    name: trimmedName.length > 0 ? trimmedName : (payload.email.split('@')[0] ?? 'Google User'),
  };
}

export class PostgresAuthVerifier implements AuthTokenVerifier {
  constructor(
    private readonly db: DatabasePool,
    private readonly jwtSecret: string | null | undefined,
    private readonly jwtIssuer: string,
    private readonly jwtAudience: string,
  ) {}

  async verifyBearerToken(token: string): Promise<AuthenticatedPrincipal> {
    if (!this.jwtSecret || this.jwtSecret.length < 32) {
      throw new ServiceUnavailableError('Authentication service is not configured: missing JWT signing secret');
    }

    const payload = verifyJwtToken(token, this.jwtSecret, this.jwtIssuer, this.jwtAudience);

    // Compute cryptographic SHA-256 hash of the presented access token
    const presentedTokenHash = crypto.createHash('sha256').update(token).digest('hex');

    // Verify session in database (ensuring session ID, user ID, stored SHA-256 token_hash, expiry, and revocation)
    const sessionRes = await this.db.query<{
      id: string;
      user_id: string;
      token_hash: string | null;
      revoked_at: Date | null;
      expires_at: Date | null;
    }>(
      'SELECT id, user_id, token_hash, revoked_at, expires_at FROM public.auth_sessions WHERE id = $1 AND user_id = $2',
      [payload.sessionId, payload.sub],
    );

    if (sessionRes.rowCount === 0 || !sessionRes.rows[0]) {
      throw new AuthenticationError('Session not found or revoked');
    }

    const session = sessionRes.rows[0];

    // CRITICAL: Require non-empty, well-formed 64-char SHA-256 hex token_hash; never allow null/empty bypass
    if (
      typeof session.token_hash !== 'string' ||
      session.token_hash.trim() === '' ||
      !SHA256_HEX_REGEX.test(session.token_hash)
    ) {
      throw new AuthenticationError('Session token hash is missing or malformed');
    }

    const storedHashBuf = Buffer.from(session.token_hash.toLowerCase(), 'hex');
    const presentedHashBuf = Buffer.from(presentedTokenHash, 'hex');
    if (storedHashBuf.length !== presentedHashBuf.length || !crypto.timingSafeEqual(storedHashBuf, presentedHashBuf)) {
      throw new AuthenticationError('Session token hash mismatch or revoked session');
    }

    if (session.revoked_at !== null && session.revoked_at !== undefined) {
      throw new AuthenticationError('Session is expired or revoked');
    }

    if (!session.expires_at) {
      throw new AuthenticationError('Session expiration is missing');
    }
    const expiresAtMs = new Date(session.expires_at).getTime();
    if (!Number.isFinite(expiresAtMs) || expiresAtMs <= Date.now()) {
      throw new AuthenticationError('Session is expired or revoked');
    }

    // Verify user record exists and is active
    const userRes = await this.db.query<{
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
    return {
      userId: user.id,
      email: user.email,
      isPlatformAdmin: user.is_platform_admin,
      sessionId: session.id,
    };
  }
}

export class PostgresTenantMembershipResolver implements TenantMembershipResolver {
  constructor(private readonly db: DatabasePool) {}

  async resolveActiveMembership(
    principal: AuthenticatedPrincipal,
    requestedBusinessId?: string,
  ): Promise<TenantContext | null> {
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
    const res = await this.db.query<{
      business_id: string;
      organization_id: string | null;
      role_code: string;
      status: string;
    }>(query, params);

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
      role: row.role_code as MemberRole,
      membershipStatus: 'ACTIVE',
    };
  }
}
