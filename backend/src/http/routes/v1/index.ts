import type { FastifyInstance } from 'fastify';
import { NotImplementedError, ValidationError } from '../../../errors/appError.js';
import type { AuditService } from '../../../security/audit.js';
import {
  buildRequireAuthenticatedHook,
  buildRequireTenantRoleHook,
  type AuthTokenVerifier,
  type TenantMembershipResolver,
} from '../../../security/authContext.js';
import {
  bankSubmissionBodySchema,
  loginBodySchema,
  parseWithSchema,
  passwordResetRequestBodySchema,
  publicMenuQuerySchema,
  registerBodySchema,
  slugParamSchema,
  updateBusinessProfileBodySchema,
  uuidParamSchema,
} from '../../validation.js';

export interface V1RouteDependencies {
  audit: AuditService;
  authVerifier?: AuthTokenVerifier;
  tenantResolver?: TenantMembershipResolver;
}

export function registerV1Routes(app: FastifyInstance, deps: V1RouteDependencies): void {
  const requireAuth = buildRequireAuthenticatedHook(deps.authVerifier);
  const requireBusinessEditor = buildRequireTenantRoleHook(
    new Set(['OWNER', 'MANAGER', 'ORG_ADMIN']),
    deps.tenantResolver,
  );
  const requireOwner = buildRequireTenantRoleHook(new Set(['OWNER', 'ORG_ADMIN']), deps.tenantResolver);
  const requireAdmin = buildRequireTenantRoleHook(new Set(['PLATFORM_ADMIN']), deps.tenantResolver);

  app.get('/api/v1', async () => ({
    service: 'AMAL 2027 API',
    apiVersion: 'v1',
    phase: '4.1-foundation',
    mvpPriority: 'DIGITAL_MENU_QR',
    endpointsImplemented: ['/health', '/health/live', '/health/ready', '/api/v1/health', '/api/v1'],
    plannedRoutesFile: 'backend/api/openapi.v1.yaml',
  }));

  // Public Zero-Login Storefront DTO route (Phase 4.2/5 DB implementation)
  app.get('/api/v1/public/m/:slug', async (request) => {
    const params = parseWithSchema(slugParamSchema, request.params, 'params');
    const query = parseWithSchema(publicMenuQuerySchema, request.query, 'query');
    throw new NotImplementedError(
      `Public storefront query for "${params.slug}" (${query.lang}) will be wired to PostgreSQL in Phase 4.2`,
    );
  });

  // Auth Contract Routes (Zod-validated, rate-limited, no fake auth)
  app.post('/api/v1/auth/register', async (request) => {
    const body = parseWithSchema(registerBodySchema, request.body, 'body');
    await deps.audit.record({
      actorUserId: null,
      actorEmail: body.email,
      businessId: null,
      action: 'AUTH_REGISTER_ATTEMPT_PHASE_4_1',
      target: body.createNewBusiness ? 'business_signup' : 'user_signup',
      sourceIp: request.ip,
      requestId: String(request.id),
    });
    throw new NotImplementedError('User registration will be activated in Phase 4.2 auth implementation');
  });

  app.post('/api/v1/auth/login', async (request) => {
    const body = parseWithSchema(loginBodySchema, request.body, 'body');
    await deps.audit.record({
      actorUserId: null,
      actorEmail: body.email,
      businessId: null,
      action: 'AUTH_LOGIN_ATTEMPT_PHASE_4_1',
      target: 'password_login',
      sourceIp: request.ip,
      requestId: String(request.id),
    });
    throw new NotImplementedError('Credential authentication will be activated in Phase 4.2');
  });

  app.post('/api/v1/auth/password-reset/request', async (request) => {
    parseWithSchema(passwordResetRequestBodySchema, request.body, 'body');
    throw new NotImplementedError('Password reset token dispatch will be activated in Phase 4.2');
  });

  app.post('/api/v1/auth/logout', { preHandler: [requireAuth] }, async () => {
    throw new NotImplementedError('Session revocation will be activated in Phase 4.2');
  });

  // Business Tenant Routes (Fail closed: 401 without Bearer token, never trusts client tenant IDs)
  app.patch(
    '/api/v1/businesses/me/profile',
    { preHandler: [requireAuth, requireBusinessEditor] },
    async (request) => {
      parseWithSchema(updateBusinessProfileBodySchema, request.body, 'body');
      throw new NotImplementedError('Business profile persistence will be activated in Phase 4.2');
    },
  );

  app.post(
    '/api/v1/businesses/me/subscriptions/bank-submissions',
    { preHandler: [requireAuth, requireOwner] },
    async (request) => {
      const idempotencyKey = request.headers['idempotency-key'];
      if (typeof idempotencyKey !== 'string' || idempotencyKey.trim().length < 8) {
        throw new ValidationError('Missing or invalid Idempotency-Key header', [
          { field: 'headers.Idempotency-Key', message: 'Required header with at least 8 characters' },
        ]);
      }
      parseWithSchema(bankSubmissionBodySchema, request.body, 'body');
      throw new NotImplementedError('Manual bank submission persistence will be activated in Phase 4.2');
    },
  );

  // Additional OpenAPI v1 route placeholders guarded fail-closed
  app.get('/api/v1/businesses/me/qr', { preHandler: [requireAuth, requireBusinessEditor] }, async () => {
    throw new NotImplementedError('Canonical QR retrieval will be activated in Phase 4.2');
  });

  app.get('/api/v1/admin/tenants', { preHandler: [requireAuth, requireAdmin] }, async () => {
    throw new NotImplementedError('Admin tenant directory will be activated in Phase 4.2');
  });

  app.post('/api/v1/admin/payments/reviews/:submissionId', { preHandler: [requireAuth, requireAdmin] }, async (request) => {
    parseWithSchema(uuidParamSchema('submissionId'), request.params, 'params');
    throw new NotImplementedError('Manual payment review will be activated in Phase 4.2');
  });
}
