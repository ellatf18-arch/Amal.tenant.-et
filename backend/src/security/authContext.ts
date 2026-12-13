import type { FastifyRequest } from 'fastify';
import { AuthenticationError, ForbiddenError, NotImplementedError } from '../errors/appError.js';

export type MemberRole =
  | 'CUSTOMER'
  | 'MENU_EDITOR'
  | 'MANAGER'
  | 'OWNER'
  | 'ORG_ADMIN'
  | 'PLATFORM_ADMIN';

/**
 * Verified server-side identity derived exclusively from a validated token and database lookup.
 * Client-supplied headers/body fields like `userId`, `role`, or `businessId` are NEVER trusted.
 */
export interface AuthenticatedPrincipal {
  userId: string;
  email: string;
  isPlatformAdmin: boolean;
  sessionId: string;
}

export interface TenantContext {
  businessId: string;
  organizationId: string | null;
  role: MemberRole;
  membershipStatus: 'ACTIVE';
}

export interface AuthTokenVerifier {
  verifyBearerToken(token: string): Promise<AuthenticatedPrincipal>;
}

export interface TenantMembershipResolver {
  resolveActiveMembership(principal: AuthenticatedPrincipal, requestedBusinessId?: string): Promise<TenantContext | null>;
}

declare module 'fastify' {
  interface FastifyRequest {
    principal?: AuthenticatedPrincipal;
    tenant?: TenantContext;
  }
}

export function extractBearerToken(request: FastifyRequest): string {
  const header = request.headers.authorization;
  if (!header || typeof header !== 'string') {
    throw new AuthenticationError('Missing Authorization Bearer header');
  }
  const [scheme, token, ...rest] = header.trim().split(/\s+/);
  if (scheme?.toLowerCase() !== 'bearer' || !token || rest.length > 0) {
    throw new AuthenticationError('Malformed Authorization Bearer header');
  }
  return token;
}

/**
 * Default-deny Phase 4.1 authentication hook interface.
 * Rejects unauthenticated callers with 401 and refuses fake authentication until Phase 4.2 verifier is bound.
 */
export function buildRequireAuthenticatedHook(verifier?: AuthTokenVerifier) {
  return async function requireAuthenticated(request: FastifyRequest): Promise<void> {
    const token = extractBearerToken(request);
    if (!verifier) {
      throw new NotImplementedError('Authentication verifier will be activated in Phase 4.2');
    }
    request.principal = await verifier.verifyBearerToken(token);
  };
}

/**
 * Default-deny Phase 4.1 tenant authorization hook interface.
 * Ensures Phase 4.2+ routes resolve tenant membership from DB rather than trusting request payloads.
 */
export function buildRequireTenantRoleHook(
  allowedRoles: ReadonlySet<MemberRole>,
  resolver?: TenantMembershipResolver,
) {
  return async function requireTenantRole(request: FastifyRequest): Promise<void> {
    const principal = request.principal;
    if (!principal) {
      throw new AuthenticationError('Authenticated principal required');
    }
    if (!resolver) {
      throw new NotImplementedError('Tenant membership resolver will be activated in Phase 4.2');
    }
    const tenant = await resolver.resolveActiveMembership(principal);
    if (!tenant || !allowedRoles.has(tenant.role)) {
      throw new ForbiddenError('Insufficient tenant role permissions');
    }
    request.tenant = tenant;
  };
}
