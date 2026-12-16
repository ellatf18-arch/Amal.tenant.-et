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
 * Client-supplied identity and role fields are NEVER trusted. A business ID may be supplied
 * only as a workspace selector; the resolver must independently verify active membership.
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

const BUSINESS_ID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

/**
 * Extracts a requested workspace identifier. This header is an untrusted selector,
 * never proof of access; PostgresTenantMembershipResolver verifies it against ACTIVE membership.
 */
function requestedBusinessIdFromRequest(request: FastifyRequest): string | undefined {
  const header = request.headers['x-amal-business-id'];
  if (header === undefined) return undefined;
  if (typeof header !== 'string' || !BUSINESS_ID_REGEX.test(header.trim())) {
    throw new ForbiddenError('Invalid business workspace selection');
  }
  return header.trim();
}

export function extractBearerToken(request: FastifyRequest): string {
  const header = request.headers.authorization;
  if (!header || typeof header !== 'string') {
    throw new AuthenticationError('Missing Authorization Bearer header');
  }
  const [scheme, token, ...rest] = header.trim().split(/\\s+/);
  if (scheme?.toLowerCase() !== 'bearer' || !token || rest.length > 0) {
    throw new AuthenticationError('Malformed Authorization Bearer header');
  }
  return token;
}

/**
 * Default-deny authentication hook. It refuses fake authentication until a verifier is bound.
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
 * Resolves a workspace from the authenticated principal. The optional X-AMAL-BUSINESS-ID
 * header selects a workspace, but the resolver must verify that the principal is an ACTIVE
 * member of that business before assigning request.tenant.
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
    const requestedBusinessId = requestedBusinessIdFromRequest(request);
    const tenant = await resolver.resolveActiveMembership(principal, requestedBusinessId);
    if (!tenant || !allowedRoles.has(tenant.role)) {
      throw new ForbiddenError('Insufficient tenant role permissions');
    }
    request.tenant = tenant;
  };
}
