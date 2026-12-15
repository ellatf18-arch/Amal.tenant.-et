import crypto from 'node:crypto';
import type { FastifyInstance } from 'fastify';
import { AuthenticationError, BadRequestError, ForbiddenError, NotImplementedError, ValidationError } from '../../../errors/appError.js';
import type { DatabasePool } from '../../../db/pool.js';
import type { AuditService } from '../../../security/audit.js';
import {
  buildRequireAuthenticatedHook,
  buildRequireTenantRoleHook,
  type AuthTokenVerifier,
  type TenantMembershipResolver,
} from '../../../security/authContext.js';
import { hashPassword, verifyPassword, signJwt, PostgresAuthVerifier, PostgresTenantMembershipResolver } from '../../../security/authVerifier.js';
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
  db: DatabasePool;
  jwtSecret: string;
  authVerifier?: AuthTokenVerifier;
  tenantResolver?: TenantMembershipResolver;
}

export function registerV1Routes(app: FastifyInstance, deps: V1RouteDependencies): void {
  const jwtSecret = deps.jwtSecret || crypto.randomBytes(32).toString('hex');
  const verifier = deps.authVerifier ?? new PostgresAuthVerifier(deps.db, jwtSecret);
  const resolver = deps.tenantResolver ?? new PostgresTenantMembershipResolver(deps.db);

  const requireAuth = buildRequireAuthenticatedHook(verifier);
  const requireBusinessEditor = buildRequireTenantRoleHook(
    new Set(['OWNER', 'MANAGER', 'ORG_ADMIN']),
    resolver,
  );
  const requireOwner = buildRequireTenantRoleHook(new Set(['OWNER', 'ORG_ADMIN']), resolver);
  const requireAdmin = buildRequireTenantRoleHook(new Set(['PLATFORM_ADMIN']), resolver);

  app.get('/api/v1', async () => ({
    service: 'AMAL 2027 API',
    apiVersion: 'v1',
    phase: '4.3-auth-security',
    mvpPriority: 'DIGITAL_MENU_QR',
    endpointsImplemented: [
      '/health',
      '/health/live',
      '/health/ready',
      '/api/v1/health',
      '/api/v1',
      '/api/v1/auth/register',
      '/api/v1/auth/login',
      '/api/v1/auth/logout',
    ],
    plannedRoutesFile: 'backend/api/openapi.v1.yaml',
  }));

  // Public Zero-Login Storefront DTO route
  app.get('/api/v1/public/m/:slug', async (request) => {
    const params = parseWithSchema(slugParamSchema, request.params, 'params');
    const query = parseWithSchema(publicMenuQuerySchema, request.query, 'query');
    throw new NotImplementedError(
      `Public storefront query for "${params.slug}" (${query.lang}) will be wired to PostgreSQL in Phase 4.2/5`,
    );
  });

  // Auth Contract Routes (Zod-validated, rate-limited, secure hashing & JWT session issuance)
  app.post('/api/v1/auth/register', async (request) => {
    const body = parseWithSchema(registerBodySchema, request.body, 'body');

    // Check if email already exists
    const existing = await deps.db.query<{ id: string }>(
      'SELECT id FROM public.users WHERE email = $1',
      [body.email.toLowerCase().trim()],
    );
    if (existing.rowCount && existing.rowCount > 0) {
      throw new BadRequestError('Email address is already registered');
    }

    const passwordHash = await hashPassword(body.password);
    const userRes = await deps.db.query<{ id: string; email: string; full_name: string; is_platform_admin: boolean }>(
      `INSERT INTO public.users (email, password_hash, full_name, auth_provider)
       VALUES ($1, $2, $3, 'EMAIL')
       RETURNING id, email, full_name, is_platform_admin`,
      [body.email.toLowerCase().trim(), passwordHash, body.fullName.trim()],
    );

    const user = userRes.rows[0];
    if (!user) {
      throw new BadRequestError('Failed to create user account');
    }

    // Create session in auth_sessions
    const sessionId = crypto.randomUUID();
    const tokenHash = crypto.createHash('sha256').update(sessionId).digest('hex');
    const expiresAt = new Date(Date.now() + 86400 * 1000); // 24 hours

    await deps.db.query(
      `INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
       VALUES ($1, $2, $3, $4, $5)`,
      [sessionId, user.id, tokenHash, expiresAt, request.ip],
    );

    const accessToken = signJwt(
      {
        sub: user.id,
        email: user.email,
        isPlatformAdmin: user.is_platform_admin,
        sessionId,
      },
      jwtSecret,
    );

    await deps.audit.record({
      actorUserId: user.id,
      actorEmail: user.email,
      businessId: null,
      action: 'AUTH_REGISTER_SUCCESS',
      target: 'user_signup',
      sourceIp: request.ip,
      requestId: String(request.id),
    });

    return {
      success: true,
      accessToken,
      user: {
        id: user.id,
        email: user.email,
        fullName: user.full_name,
        isPlatformAdmin: user.is_platform_admin,
      },
    };
  });

  app.post('/api/v1/auth/login', async (request) => {
    const body = parseWithSchema(loginBodySchema, request.body, 'body');

    const userRes = await deps.db.query<{
      id: string;
      email: string;
      password_hash: string | null;
      full_name: string;
      is_platform_admin: boolean;
      deleted_at: Date | null;
    }>(
      `SELECT id, email, password_hash, full_name, is_platform_admin, deleted_at
       FROM public.users
       WHERE email = $1 AND deleted_at IS NULL`,
      [body.email.toLowerCase().trim()],
    );

    const user = userRes.rows[0];
    const passwordValid = user && user.password_hash ? await verifyPassword(body.password, user.password_hash) : false;

    if (!user || !passwordValid) {
      await deps.audit.record({
        actorUserId: null,
        actorEmail: body.email,
        businessId: null,
        action: 'AUTH_LOGIN_FAILED',
        target: 'password_login',
        sourceIp: request.ip,
        requestId: String(request.id),
      });
      // Generic error message to prevent account enumeration
      throw new AuthenticationError('Invalid email or password');
    }

    const sessionId = crypto.randomUUID();
    const tokenHash = crypto.createHash('sha256').update(sessionId).digest('hex');
    const expiresAt = new Date(Date.now() + 86400 * 1000);

    await deps.db.query(
      `INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
       VALUES ($1, $2, $3, $4, $5)`,
      [sessionId, user.id, tokenHash, expiresAt, request.ip],
    );

    const accessToken = signJwt(
      {
        sub: user.id,
        email: user.email,
        isPlatformAdmin: user.is_platform_admin,
        sessionId,
      },
      jwtSecret,
    );

    await deps.audit.record({
      actorUserId: user.id,
      actorEmail: user.email,
      businessId: null,
      action: 'AUTH_LOGIN_SUCCESS',
      target: 'password_login',
      sourceIp: request.ip,
      requestId: String(request.id),
    });

    return {
      success: true,
      accessToken,
      user: {
        id: user.id,
        email: user.email,
        fullName: user.full_name,
        isPlatformAdmin: user.is_platform_admin,
      },
    };
  });

  app.post('/api/v1/auth/password-reset/request', async (request) => {
    parseWithSchema(passwordResetRequestBodySchema, request.body, 'body');
    throw new NotImplementedError('Password reset token dispatch will be activated in Phase 4.3+');
  });

  app.post('/api/v1/auth/logout', { preHandler: [requireAuth] }, async (request) => {
    const principal = request.principal;
    if (principal && principal.sessionId) {
      await deps.db.query(
        'UPDATE public.auth_sessions SET revoked_at = now() WHERE id = $1',
        [principal.sessionId],
      );
      await deps.audit.record({
        actorUserId: principal.userId,
        actorEmail: principal.email,
        businessId: null,
        action: 'AUTH_LOGOUT_SUCCESS',
        target: 'session_revocation',
        sourceIp: request.ip,
        requestId: String(request.id),
      });
    }
    return { success: true, message: 'Logged out successfully' };
  });

  // Business Tenant Routes (Fail closed: 401 without Bearer token, never trusts client tenant IDs)
  app.patch(
    '/api/v1/businesses/me/profile',
    { preHandler: [requireAuth, requireBusinessEditor] },
    async (request) => {
      parseWithSchema(updateBusinessProfileBodySchema, request.body, 'body');
      throw new NotImplementedError('Business profile persistence will be activated in Phase 4.2/5');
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
      throw new NotImplementedError('Manual bank submission persistence will be activated in Phase 4.2/5');
    },
  );

  app.get('/api/v1/businesses/me/qr', { preHandler: [requireAuth, requireBusinessEditor] }, async () => {
    throw new NotImplementedError('Canonical QR retrieval will be activated in Phase 4.2/5');
  });

  app.get('/api/v1/admin/tenants', { preHandler: [requireAuth, requireAdmin] }, async () => {
    throw new NotImplementedError('Admin tenant directory will be activated in Phase 4.2/5');
  });

  app.post('/api/v1/admin/payments/reviews/:submissionId', { preHandler: [requireAuth, requireAdmin] }, async (request) => {
    parseWithSchema(uuidParamSchema('submissionId'), request.params, 'params');
    throw new NotImplementedError('Manual payment review will be activated in Phase 4.2/5');
  });
}
