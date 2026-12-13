import { AuthenticationError, ForbiddenError, NotImplementedError } from '../errors/appError.js';
export function extractBearerToken(request) {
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
export function buildRequireAuthenticatedHook(verifier) {
    return async function requireAuthenticated(request) {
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
export function buildRequireTenantRoleHook(allowedRoles, resolver) {
    return async function requireTenantRole(request) {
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
//# sourceMappingURL=authContext.js.map