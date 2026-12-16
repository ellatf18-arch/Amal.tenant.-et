import crypto from 'node:crypto';
import type { FastifyInstance } from 'fastify';
import {
  AuthenticationError,
  BadRequestError,
  ForbiddenError,
  NotFoundError,
  NotImplementedError,
  ServiceUnavailableError,
  ValidationError,
} from '../../../errors/appError.js';
import type { DatabasePool } from '../../../db/pool.js';
import type { AuditService } from '../../../security/audit.js';
import {
  buildRequireAuthenticatedHook,
  buildRequireTenantRoleHook,
  type AuthTokenVerifier,
  type TenantMembershipResolver,
} from '../../../security/authContext.js';
import {
  hashPassword,
  verifyPassword,
  signJwt,
  verifyGoogleIdToken,
  PostgresAuthVerifier,
  PostgresTenantMembershipResolver,
  type GoogleOAuth2ClientFactory,
} from '../../../security/authVerifier.js';
import {
  UnconfiguredEmailDeliveryService,
  type EmailDeliveryService,
} from '../../../security/emailDelivery.js';
import {
  bankSubmissionBodySchema,
  googleAuthBodySchema,
  loginBodySchema,
  parseWithSchema,
  passwordResetConfirmBodySchema,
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
  jwtSecret: string | null;
  jwtIssuer?: string;
  jwtAudience?: string;
  jwtTtlSeconds?: number;
  googleClientId?: string | null;
  authVerifier?: AuthTokenVerifier;
  tenantResolver?: TenantMembershipResolver;
  emailDeliveryService?: EmailDeliveryService;
  googleClientFactory?: GoogleOAuth2ClientFactory;
}

// Constant-time dummy scrypt hash used when an email is not found during login
// to prevent timing-based account enumeration.
const DUMMY_PASSWORD_HASH =
  '00000000000000000000000000000000:' + '0'.repeat(128);

export function registerV1Routes(app: FastifyInstance, deps: V1RouteDependencies): void {
  const jwtSecret = deps.jwtSecret;
  const jwtIssuer = deps.jwtIssuer ?? 'https://api.amal.et';
  const jwtAudience = deps.jwtAudience ?? 'amal-platform';
  const jwtTtlSeconds = deps.jwtTtlSeconds ?? 900;
  const googleClientId = deps.googleClientId ?? null;
  const emailDelivery = deps.emailDeliveryService ?? new UnconfiguredEmailDeliveryService();

  const requireConfiguredJwtSecret = (): string => {
    if (!jwtSecret || jwtSecret.length < 32) {
      throw new ServiceUnavailableError('Authentication service is not configured: missing JWT_ACCESS_SECRET');
    }
    return jwtSecret;
  };

  const verifier = deps.authVerifier ?? new PostgresAuthVerifier(deps.db, jwtSecret, jwtIssuer, jwtAudience);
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
    phase: '4.3-security-remediation',
    mvpPriority: 'DIGITAL_MENU_QR',
    endpointsImplemented: [
      '/health',
      '/health/live',
      '/health/ready',
      '/api/v1/health',
      '/api/v1',
      '/api/v1/auth/register',
      '/api/v1/auth/login',
      '/api/v1/auth/google',
      '/api/v1/auth/password-reset/request',
      '/api/v1/auth/password-reset/confirm',
      '/api/v1/auth/logout',
      '/api/v1/public/m/:slug',
      '/api/v1/businesses/me/profile',
    ],
    plannedRoutesFile: 'backend/api/openapi.v1.yaml',
  }));

  // Public Zero-Login Storefront DTO route
  app.get('/api/v1/public/m/:slug', async (request) => {
    const params = parseWithSchema(slugParamSchema, request.params, 'params');
    const query = parseWithSchema(publicMenuQuerySchema, request.query, 'query');

    const bizRes = await deps.db.query<{
      id: string;
      slug: string;
      name: string;
      tagline_en: string;
      tagline_am: string;
      tagline_om: string;
      city: string;
      region: string;
      country: string;
      address: string;
      opening_hours: string;
      is_open: boolean;
      phone: string;
      whatsapp_handle: string | null;
      telegram_handle: string | null;
      cover_image_url: string | null;
      logo_url: string | null;
      direct_telebirr_number: string | null;
      direct_cbe_birr_number: string | null;
      direct_cbe_account: string | null;
      direct_bank_notes: string | null;
      category_code: string;
      category_name_en: string;
      category_name_am: string;
      category_name_om: string;
    }>(
      `SELECT b.*, c.code AS category_code, c.name_en AS category_name_en, c.name_am AS category_name_am, c.name_om AS category_name_om
       FROM public.businesses b
       JOIN public.business_categories c ON c.id = b.category_id
       WHERE b.slug = $1 AND b.is_published = TRUE AND b.deleted_at IS NULL`,
      [params.slug],
    );

    if (bizRes.rowCount === 0 || !bizRes.rows[0]) {
      throw new NotFoundError(`Business storefront "${params.slug}" not found`);
    }

    const business = bizRes.rows[0];
    const businessId = business.id;

    const [catRes, prodRes] = await Promise.all([
      deps.db.query<{
        id: string;
        name_en: string;
        name_am: string;
        name_om: string;
        sort_order: number;
      }>(
        `SELECT id, name_en, name_am, name_om, sort_order
         FROM public.product_categories
         WHERE business_id = $1 AND is_visible = TRUE AND deleted_at IS NULL
         ORDER BY sort_order ASC, name_en ASC`,
        [businessId],
      ),
      deps.db.query<{
        id: string;
        category_id: string;
        name_en: string;
        name_am: string;
        name_om: string;
        description_en: string;
        description_am: string;
        description_om: string;
        ingredients_text: string;
        variants_text: string | null;
        price_etb_cents: string;
        dietary_tag: string;
        cdn_url: string | null;
      }>(
        `SELECT p.id, p.category_id, p.name_en, p.name_am, p.name_om,
                p.description_en, p.description_am, p.description_om,
                p.ingredients_text, p.variants_text, p.price_etb_cents, p.dietary_tag,
                m.cdn_url
         FROM public.products p
         LEFT JOIN public.product_media m ON m.product_id = p.id AND m.is_primary = TRUE
         WHERE p.business_id = $1 AND p.is_available = TRUE AND p.deleted_at IS NULL
         ORDER BY p.sort_order ASC, p.name_en ASC`,
        [businessId],
      ),
    ]);

    const lang = query.lang;
    const getLocalized = (en: string, am: string, om: string) => {
      if (lang === 'AM' && am) return am;
      if (lang === 'OM' && om) return om;
      return en;
    };

    return {
      success: true,
      storefront: {
        id: business.id,
        slug: business.slug,
        name: business.name,
        tagline: getLocalized(business.tagline_en, business.tagline_am, business.tagline_om),
        category: {
          code: business.category_code,
          name: getLocalized(business.category_name_en, business.category_name_am, business.category_name_om),
        },
        location: {
          city: business.city,
          region: business.region,
          country: business.country,
          address: business.address,
        },
        contact: {
          phone: business.phone,
          whatsapp: business.whatsapp_handle,
          telegram: business.telegram_handle,
        },
        operations: {
          openingHours: business.opening_hours,
          isOpen: business.is_open,
        },
        branding: {
          coverImageUrl: business.cover_image_url,
          logoUrl: business.logo_url,
        },
        directPayment: {
          telebirr: business.direct_telebirr_number,
          cbeBirr: business.direct_cbe_birr_number,
          cbeAccount: business.direct_cbe_account,
          notes: business.direct_bank_notes,
        },
        categories: catRes.rows.map((c) => ({
          id: c.id,
          name: getLocalized(c.name_en, c.name_am, c.name_om),
          sortOrder: c.sort_order,
        })),
        products: prodRes.rows.map((p) => ({
          id: p.id,
          categoryId: p.category_id,
          name: getLocalized(p.name_en, p.name_am, p.name_om),
          description: getLocalized(p.description_en, p.description_am, p.description_om),
          ingredients: p.ingredients_text,
          variants: p.variants_text,
          priceEtbCents: Number(p.price_etb_cents),
          priceEtb: Number(p.price_etb_cents) / 100,
          dietaryTag: p.dietary_tag,
          imageUrl: p.cdn_url,
        })),
      },
    };
  });

  // Auth Contract Routes (Zod-validated, rate-limited, transactional session issuance)
  app.post('/api/v1/auth/register', async (request) => {
    const body = parseWithSchema(registerBodySchema, request.body, 'body');
    const secret = requireConfiguredJwtSecret();
    const normalizedEmail = body.email.toLowerCase().trim();
    const passwordHash = await hashPassword(body.password);

    const { user, accessToken } = await deps.db.withTransaction(async (client) => {
      const existing = await client.query<{ id: string }>(
        'SELECT id FROM public.users WHERE email = $1',
        [normalizedEmail],
      );
      if (existing.rowCount && existing.rowCount > 0) {
        throw new BadRequestError('Email address is already registered');
      }

      const userRes = await client.query<{
        id: string;
        email: string;
        full_name: string;
        is_platform_admin: boolean;
      }>(
        `INSERT INTO public.users (email, password_hash, full_name, auth_provider)
         VALUES ($1, $2, $3, 'EMAIL')
         RETURNING id, email, full_name, is_platform_admin`,
        [normalizedEmail, passwordHash, body.fullName.trim()],
      );

      const createdUser = userRes.rows[0];
      if (!createdUser) {
        throw new BadRequestError('Failed to create user account');
      }

      const sessionId = crypto.randomUUID();
      const expiresAt = new Date(Date.now() + jwtTtlSeconds * 1000);
      const token = signJwt(
        {
          sub: createdUser.id,
          email: createdUser.email,
          isPlatformAdmin: createdUser.is_platform_admin,
          sessionId,
        },
        secret,
        jwtIssuer,
        jwtAudience,
        jwtTtlSeconds,
      );

      const tokenHash = crypto.createHash('sha256').update(token).digest('hex');

      await client.query(
        `INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
         VALUES ($1, $2, $3, $4, $5)`,
        [sessionId, createdUser.id, tokenHash, expiresAt, request.ip],
      );

      return { user: createdUser, accessToken: token };
    });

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
    const secret = requireConfiguredJwtSecret();
    const normalizedEmail = body.email.toLowerCase().trim();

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
      [normalizedEmail],
    );

    const user = userRes.rows[0];
    const hashToVerify = user?.password_hash ?? DUMMY_PASSWORD_HASH;
    const passwordMatches = await verifyPassword(body.password, hashToVerify);
    const passwordValid = Boolean(user && user.password_hash && passwordMatches);

    if (!user || !passwordValid) {
      await deps.audit.record({
        actorUserId: null,
        actorEmail: normalizedEmail,
        businessId: null,
        action: 'AUTH_LOGIN_FAILED',
        target: 'password_login',
        sourceIp: request.ip,
        requestId: String(request.id),
      });
      throw new AuthenticationError('Invalid email or password');
    }

    const sessionId = crypto.randomUUID();
    const expiresAt = new Date(Date.now() + jwtTtlSeconds * 1000);
    const accessToken = signJwt(
      {
        sub: user.id,
        email: user.email,
        isPlatformAdmin: user.is_platform_admin,
        sessionId,
      },
      secret,
      jwtIssuer,
      jwtAudience,
      jwtTtlSeconds,
    );
    const tokenHash = crypto.createHash('sha256').update(accessToken).digest('hex');

    await deps.db.withTransaction(async (client) => {
      await client.query(
        `INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
         VALUES ($1, $2, $3, $4, $5)`,
        [sessionId, user.id, tokenHash, expiresAt, request.ip],
      );
    });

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

  app.post('/api/v1/auth/google', async (request) => {
    const body = parseWithSchema(googleAuthBodySchema, request.body, 'body');
    const secret = requireConfiguredJwtSecret();
    const googleProfile = await verifyGoogleIdToken(
      body.idToken,
      googleClientId,
      deps.googleClientFactory ? { clientFactory: deps.googleClientFactory } : undefined,
    );
    const normalizedEmail = googleProfile.email.toLowerCase().trim();

    const { user, accessToken } = await deps.db.withTransaction(async (client) => {
      const userRes = await client.query<{
        id: string;
        email: string;
        full_name: string;
        is_platform_admin: boolean;
        google_sub: string | null;
      }>(
        `SELECT id, email, full_name, is_platform_admin, google_sub
         FROM public.users
         WHERE (google_sub = $1 OR email = $2) AND deleted_at IS NULL
         LIMIT 1`,
        [googleProfile.sub, normalizedEmail],
      );

      let authenticatedUser = userRes.rows[0];
      if (authenticatedUser) {
        if (authenticatedUser.google_sub && authenticatedUser.google_sub !== googleProfile.sub) {
          throw new AuthenticationError('Google identity subject mismatch for this account');
        }
        if (!authenticatedUser.google_sub) {
          await client.query(
            `UPDATE public.users
             SET google_sub = $1, email_verified_at = COALESCE(email_verified_at, now()), updated_at = now()
             WHERE id = $2`,
            [googleProfile.sub, authenticatedUser.id],
          );
        }
      } else {
        const insertRes = await client.query<{
          id: string;
          email: string;
          full_name: string;
          is_platform_admin: boolean;
          google_sub: string | null;
        }>(
          `INSERT INTO public.users (email, auth_provider, google_sub, full_name, email_verified_at)
           VALUES ($1, 'GOOGLE', $2, $3, now())
           RETURNING id, email, full_name, is_platform_admin, google_sub`,
          [normalizedEmail, googleProfile.sub, googleProfile.name],
        );
        authenticatedUser = insertRes.rows[0];
      }

      if (!authenticatedUser) {
        throw new BadRequestError('Failed to authenticate Google user');
      }

      const sessionId = crypto.randomUUID();
      const expiresAt = new Date(Date.now() + jwtTtlSeconds * 1000);
      const token = signJwt(
        {
          sub: authenticatedUser.id,
          email: authenticatedUser.email,
          isPlatformAdmin: authenticatedUser.is_platform_admin,
          sessionId,
        },
        secret,
        jwtIssuer,
        jwtAudience,
        jwtTtlSeconds,
      );
      const tokenHash = crypto.createHash('sha256').update(token).digest('hex');

      await client.query(
        `INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
         VALUES ($1, $2, $3, $4, $5)`,
        [sessionId, authenticatedUser.id, tokenHash, expiresAt, request.ip],
      );

      return { user: authenticatedUser, accessToken: token };
    });

    await deps.audit.record({
      actorUserId: user.id,
      actorEmail: user.email,
      businessId: null,
      action: 'AUTH_GOOGLE_SUCCESS',
      target: 'google_login',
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

  // Password reset request: fails closed without exposing account existence or tokens when email delivery is unconfigured
  app.post('/api/v1/auth/password-reset/request', async (request) => {
    const body = parseWithSchema(passwordResetRequestBodySchema, request.body, 'body');

    if (!emailDelivery.isConfigured()) {
      throw new ServiceUnavailableError(
        'Password reset email delivery is unavailable because no email provider is configured',
      );
    }

    const email = body.email.toLowerCase().trim();
    const userRes = await deps.db.query<{ id: string; email: string }>(
      'SELECT id, email FROM public.users WHERE email = $1 AND deleted_at IS NULL',
      [email],
    );

    const user = userRes.rows[0];
    if (userRes.rowCount && userRes.rowCount > 0 && user) {
      const rawToken = crypto.randomBytes(32).toString('hex');
      const tokenHash = crypto.createHash('sha256').update(rawToken).digest('hex');
      const expiresAt = new Date(Date.now() + 3600 * 1000);

      await deps.db.withTransaction(async (client) => {
        await client.query(
          'UPDATE public.password_reset_tokens SET used_at = now() WHERE user_id = $1 AND used_at IS NULL',
          [user.id],
        );
        await client.query(
          `INSERT INTO public.password_reset_tokens (user_id, token_hash, expires_at) VALUES ($1, $2, $3)`,
          [user.id, tokenHash, expiresAt],
        );
        await emailDelivery.sendPasswordResetEmail({
          toEmail: user.email,
          resetToken: rawToken,
          expiresAt,
        });
      });

      await deps.audit.record({
        actorUserId: user.id,
        actorEmail: user.email,
        businessId: null,
        action: 'PASSWORD_RESET_REQUESTED',
        target: 'password_reset',
        sourceIp: request.ip,
        requestId: String(request.id),
      });
    }

    return {
      success: true,
      message: 'If an account with that email exists, password reset instructions have been sent.',
    };
  });

  // Password reset confirmation: atomic single-use claim + transactional password update + full session revocation
  app.post('/api/v1/auth/password-reset/confirm', async (request) => {
    const body = parseWithSchema(passwordResetConfirmBodySchema, request.body, 'body');
    const tokenHash = crypto.createHash('sha256').update(body.token).digest('hex');
    const newPasswordHash = await hashPassword(body.newPassword);

    const { userId, email } = await deps.db.withTransaction(async (client) => {
      const claimedRes = await client.query<{ id: string; user_id: string }>(
        `UPDATE public.password_reset_tokens
         SET used_at = now()
         WHERE token_hash = $1 AND used_at IS NULL AND expires_at > now()
         RETURNING id, user_id`,
        [tokenHash],
      );

      if (claimedRes.rowCount === 0 || !claimedRes.rows[0]) {
        throw new BadRequestError('Invalid or expired password reset token');
      }

      const resetRecord = claimedRes.rows[0];
      const userUpdateRes = await client.query<{ id: string; email: string }>(
        'UPDATE public.users SET password_hash = $1, updated_at = now() WHERE id = $2 AND deleted_at IS NULL RETURNING id, email',
        [newPasswordHash, resetRecord.user_id],
      );

      if (userUpdateRes.rowCount === 0 || !userUpdateRes.rows[0]) {
        throw new BadRequestError('Invalid or expired password reset token');
      }

      await client.query(
        'UPDATE public.auth_sessions SET revoked_at = now() WHERE user_id = $1 AND revoked_at IS NULL',
        [resetRecord.user_id],
      );

      return {
        userId: userUpdateRes.rows[0].id,
        email: userUpdateRes.rows[0].email,
      };
    });

    await deps.audit.record({
      actorUserId: userId,
      actorEmail: email,
      businessId: null,
      action: 'PASSWORD_RESET_COMPLETED',
      target: 'password_reset',
      sourceIp: request.ip,
      requestId: String(request.id),
    });

    return {
      success: true,
      message: 'Password successfully reset. Please log in with your new password.',
    };
  });

  app.post('/api/v1/auth/logout', { preHandler: [requireAuth] }, async (request) => {
    const principal = request.principal;
    if (principal && principal.sessionId) {
      await deps.db.query(
        'UPDATE public.auth_sessions SET revoked_at = now() WHERE id = $1 AND user_id = $2 AND revoked_at IS NULL',
        [principal.sessionId, principal.userId],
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
      const body = parseWithSchema(updateBusinessProfileBodySchema, request.body, 'body');
      const tenant = request.tenant;
      if (!tenant) {
        throw new ForbiddenError('Tenant context required');
      }
      const businessId = tenant.businessId;

      const updates: string[] = [];
      const values: unknown[] = [];
      let idx = 1;

      const mapping: Record<string, keyof typeof body> = {
        name: 'name',
        tagline_en: 'taglineEn',
        tagline_am: 'taglineAm',
        tagline_om: 'taglineOm',
        opening_hours: 'openingHours',
        address: 'address',
        phone: 'phone',
        whatsapp_handle: 'whatsappHandle',
        telegram_handle: 'telegramHandle',
        is_open: 'isOpen',
        direct_telebirr_number: 'directTelebirrNumber',
        direct_cbe_birr_number: 'directCbeBirrNumber',
        direct_cbe_account: 'directCbeAccount',
      };

      for (const [col, key] of Object.entries(mapping)) {
        if (body[key] !== undefined) {
          updates.push(`${col} = $${idx++}`);
          values.push(body[key]);
        }
      }

      if (updates.length === 0) {
        return { success: true, message: 'No changes provided' };
      }

      updates.push(`updated_at = now()`);
      values.push(businessId);

      const query = `UPDATE public.businesses SET ${updates.join(', ')} WHERE id = $${idx} RETURNING *`;
      const res = await deps.db.query(query, values);

      await deps.audit.record({
        actorUserId: request.principal?.userId ?? null,
        actorEmail: request.principal?.email ?? 'system@amal.et',
        businessId,
        action: 'BUSINESS_PROFILE_UPDATED',
        target: 'business_profile',
        sourceIp: request.ip,
        requestId: String(request.id),
      });

      return { success: true, business: res.rows[0] };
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
