import crypto from 'node:crypto';
import type { DatabasePool } from '../db/pool.js';
import { AuthenticationError, ForbiddenError } from '../errors/appError.js';
import type { AuthenticatedPrincipal, AuthTokenVerifier, MemberRole, TenantContext, TenantMembershipResolver } from './authContext.js';

const ISSUER = 'amal.et';
const AUDIENCE = 'amal-api';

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
  expiresInSeconds = 86400,
): string {
  const header = Buffer.from(JSON.stringify({ alg: 'HS256', typ: 'JWT' })).toString('base64url');
  const now = Math.floor(Date.now() / 1000);
  const fullPayload: JwtPayload = {
    ...payload,
    iss: ISSUER,
    aud: AUDIENCE,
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

export function verifyJwtToken(token: string, secret: string): JwtPayload {
  const parts = token.split('.');
  if (parts.length !== 3) {
    throw new AuthenticationError('Malformed JWT token structure');
  }
  const [headerB64, bodyB64, signatureB64] = parts;
  if (!headerB64 || !bodyB64 || !signatureB64) {
    throw new AuthenticationError('Malformed JWT token parts');
  }

  const expectedSig = crypto
    .createHmac('sha256', secret)
    .update(`${headerB64}.${bodyB64}`)
    .digest('base64url');

  const sigBuffer = Buffer.from(signatureB64);
  const expectedBuffer = Buffer.from(expectedSig);
  if (sigBuffer.length !== expectedBuffer.length || !crypto.timingSafeEqual(sigBuffer, expectedBuffer)) {
    throw new AuthenticationError('Invalid JWT token signature');
  }

  let payload: JwtPayload;
  try {
    payload = JSON.parse(Buffer.from(bodyB64, 'base64url').toString('utf8')) as JwtPayload;
  } catch {
    throw new AuthenticationError('Malformed JWT token payload JSON');
  }

  if (payload.iss !== ISSUER) {
    throw new AuthenticationError('Invalid JWT issuer');
  }
  if (payload.aud !== AUDIENCE) {
    throw new AuthenticationError('Invalid JWT audience');
  }
  const now = Math.floor(Date.now() / 1000);
  if (payload.exp && payload.exp < now) {
    throw new AuthenticationError('Expired JWT token');
  }

  return payload;
}

export class PostgresAuthVerifier implements AuthTokenVerifier {
  constructor(
    private readonly db: DatabasePool,
    private readonly jwtSecret: string,
  ) {}

  async verifyBearerToken(token: string): Promise<AuthenticatedPrincipal> {
    const payload = verifyJwtToken(token, this.jwtSecret);

    // Verify session in database (ensuring not revoked or expired)
    const sessionRes = await this.db.query<{
      id: string;
      user_id: string;
      revoked_at: Date | null;
      expires_at: Date;
    }>(
      'SELECT id, user_id, revoked_at, expires_at FROM public.auth_sessions WHERE id = $1 AND user_id = $2',
      [payload.sessionId, payload.sub],
    );

    if (sessionRes.rowCount === 0 || !sessionRes.rows[0]) {
      throw new AuthenticationError('Session not found or revoked');
    }

    const session = sessionRes.rows[0];
    if (session.revoked_at || (session.expires_at && new Date(session.expires_at) < new Date())) {
      throw new AuthenticationError('Session is expired or revoked');
    }

    // Verify user record exists and status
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
    // If platform admin and no specific business requested, or resolving business membership:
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
