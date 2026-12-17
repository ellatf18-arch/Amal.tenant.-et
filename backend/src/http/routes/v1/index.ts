import crypto from 'node:crypto';
import { createQrCode } from '../../../vendor/qrcode-generator.js';
import type { FastifyInstance } from 'fastify';
import { AuthenticationError, BadRequestError, ForbiddenError, NotFoundError, NotImplementedError, ServiceUnavailableError, ValidationError } from '../../../errors/appError.js';
import type { DatabasePool } from '../../../db/pool.js';
import type { AuditService } from '../../../security/audit.js';
import {
  buildRequireAuthenticatedHook,
  buildRequireTenantRoleHook,
  type AuthTokenVerifier,
  type TenantMembershipResolver,
} from '../../../security/authContext.js';
import { hashPassword, verifyPassword, signJwt, verifyGoogleIdToken, PostgresAuthVerifier, PostgresTenantMembershipResolver } from '../../../security/authVerifier.js';
import {
  bankSubmissionBodySchema,
  createCategoryBodySchema,
  createProductBodySchema,
  googleAuthBodySchema,
  loginBodySchema,
  parseWithSchema,
  passwordResetConfirmBodySchema,
  publicMenuQuerySchema,
  registerBodySchema,
  slugParamSchema,
  updateBusinessProfileBodySchema,
  updateCategoryBodySchema,
  updateProductBodySchema,
  uuidParamSchema,
} from '../../validation.js';

export interface V1RouteDependencies {
  audit: AuditService;
  db: DatabasePool;
  jwtSecret: string;
  jwtIssuer?: string;
  jwtAudience?: string;
  jwtTtlSeconds?: number;
  googleClientId?: string;
  authVerifier?: AuthTokenVerifier;
  tenantResolver?: TenantMembershipResolver;
}

function createQrSvg(payload: string): string {
  const code = createQrCode(0, 'M');
  code.addData(payload);
  code.make();
  return code.createSvgTag({
    cellSize: 8,
    margin: 32,
    scalable: false,
    alt: { text: 'AMAL digital menu QR code' },
  });
}

function createBusinessSlug(name: string): string {
  const base = name
    .normalize('NFKD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 56) || 'business';
  return `${base}-${crypto.randomBytes(3).toString('hex')}`;
}

export function registerV1Routes(app: FastifyInstance, deps: V1RouteDependencies): void {
  const jwtSecret = deps.jwtSecret;
  if (!jwtSecret || jwtSecret.length < 32) {
    throw new Error('A secure JWT secret of at least 32 characters is required for backend operation');
  }
  const jwtIssuer = deps.jwtIssuer ?? 'https://api.amal.et';
  const jwtAudience = deps.jwtAudience ?? 'amal-platform';
  const jwtTtlSeconds = deps.jwtTtlSeconds ?? 900;
  const googleClientId = deps.googleClientId ?? process.env.GOOGLE_CLIENT_ID;

  const verifier = deps.authVerifier ?? new PostgresAuthVerifier(deps.db, jwtSecret, jwtIssuer, jwtAudience);
  const resolver = deps.tenantResolver ?? new PostgresTenantMembershipResolver(deps.db);

  const requireAuth = buildRequireAuthenticatedHook(verifier);
  const requireBusinessEditor = buildRequireTenantRoleHook(
    new Set(['OWNER', 'MANAGER', 'ORG_ADMIN']),
    resolver,
  );
  const requireOwner = buildRequireTenantRoleHook(new Set(['OWNER', 'ORG_ADMIN']), resolver);
  const requireBusinessOwner = buildRequireTenantRoleHook(new Set(['OWNER']), resolver);
  const requireMenuEditor = buildRequireTenantRoleHook(
    new Set(['OWNER', 'MANAGER', 'MENU_EDITOR', 'ORG_ADMIN']),
    resolver,
  );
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
      '/api/v1/businesses/me/workspaces',
      '/api/v1/businesses/me/profile',
      '/api/v1/businesses/me/categories',
      '/api/v1/businesses/me/products',
      '/api/v1/businesses/me/publish',
      '/api/v1/businesses/me/qr',
      '/api/v1/businesses/me/qr.svg',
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
      `SELECT
         business_id AS id, slug, name, tagline_en, tagline_am, tagline_om,
         city, region, country, address, opening_hours, is_open, phone,
         whatsapp_handle, telegram_handle, cover_image_url, logo_url,
         direct_telebirr_number, direct_cbe_birr_number, direct_cbe_account,
         direct_bank_notes, category_code,
         category_en AS category_name_en,
         category_am AS category_name_am,
         category_om AS category_name_om
       FROM public.public_storefronts
       WHERE slug = $1`,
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

  // Auth Contract Routes (Zod-validated, rate-limited, secure hashing & JWT session issuance)
  app.post('/api/v1/auth/register', async (request, reply) => {
    const body = parseWithSchema(registerBodySchema, request.body, 'body');

    const email = body.email.toLowerCase().trim();
    const existing = await deps.db.query<{ id: string }>(
      'SELECT id FROM public.amal_auth_lookup_user_by_email($1)',
      [email],
    );
    if (existing.rowCount && existing.rowCount > 0) {
      throw new BadRequestError('Email address is already registered');
    }

    const passwordHash = await hashPassword(body.password);
    const userId = crypto.randomUUID();
    const sessionId = crypto.randomUUID();
    const expiresAt = new Date(Date.now() + jwtTtlSeconds * 1000);
    const accessToken = signJwt(
      { sub: userId, email, isPlatformAdmin: false, sessionId },
      jwtSecret,
      jwtIssuer,
      jwtAudience,
      jwtTtlSeconds,
    );
    const tokenHash = crypto.createHash('sha256').update(accessToken).digest('hex');

    const registration = await deps.db.withNewUserTransaction(userId, async (client) => {
      const userRes = await client.query<{
        id: string;
        email: string;
        full_name: string;
        is_platform_admin: boolean;
      }>(
        `INSERT INTO public.users (id, email, password_hash, full_name, auth_provider)
         VALUES ($1, $2, $3, $4, 'EMAIL')
         RETURNING id, email, full_name, is_platform_admin`,
        [userId, email, passwordHash, body.fullName.trim()],
      );
      const createdUser = userRes.rows[0];
      if (!createdUser) {
        throw new ServiceUnavailableError('User account creation did not return a database record');
      }

      await client.query(
        `INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
         VALUES ($1, $2, $3, $4, $5)`,
        [sessionId, userId, tokenHash, expiresAt, request.ip],
      );

      let createdBusiness: {
        id: string;
        slug: string;
        name: string;
        categoryCode: string;
        city: string;
        address: string;
        phone: string;
        published: boolean;
      } | null = null;

      if (body.createNewBusiness) {
        const categoryCode = body.categoryCode!.trim().toUpperCase();
        const categoryRes = await client.query<{
          id: string;
          code: string;
          supports_menu_catalog: boolean;
        }>(
          'SELECT id, code, supports_menu_catalog FROM public.business_categories WHERE code = $1',
          [categoryCode],
        );
        const category = categoryRes.rows[0];
        if (!category || !category.supports_menu_catalog) {
          throw new BadRequestError('Selected business category is unavailable for digital menus');
        }

        const ownerRoleRes = await client.query<{ id: string }>(
          "SELECT id FROM public.roles WHERE code = 'OWNER' AND scope_type = 'BUSINESS' LIMIT 1",
        );
        const ownerRole = ownerRoleRes.rows[0];
        if (!ownerRole) {
          throw new ServiceUnavailableError('Business OWNER role is not configured');
        }

        const slug = createBusinessSlug(body.businessName!);
        const city = body.city?.trim() || 'Jimma';
        const businessRes = await client.query<{
          id: string;
          slug: string;
          name: string;
          city: string;
          address: string;
          phone: string;
          is_published: boolean;
        }>(
          `INSERT INTO public.businesses
             (owner_user_id, category_id, slug, name, city, address, phone, is_published)
           VALUES ($1, $2, $3, $4, $5, $6, $7, FALSE)
           RETURNING id, slug, name, city, address, phone, is_published`,
          [
            userId,
            category.id,
            slug,
            body.businessName!.trim(),
            city,
            body.businessAddress!.trim(),
            body.phone!.trim(),
          ],
        );
        const business = businessRes.rows[0];
        if (!business) {
          throw new ServiceUnavailableError('Business creation did not return a database record');
        }

        await client.query(
          `INSERT INTO public.memberships (user_id, business_id, role_id, status)
           VALUES ($1, $2, $3, 'ACTIVE')`,
          [userId, business.id, ownerRole.id],
        );

        createdBusiness = {
          id: business.id,
          slug: business.slug,
          name: business.name,
          categoryCode: category.code,
          city: business.city,
          address: business.address,
          phone: business.phone,
          published: business.is_published,
        };
      }

      return { user: createdUser, business: createdBusiness };
    });

    await deps.audit.record({
      actorUserId: registration.user.id,
      actorEmail: registration.user.email,
      businessId: null,
      action: 'AUTH_REGISTER_SUCCESS',
      target: 'user_signup',
      sourceIp: request.ip,
      requestId: String(request.id),
    });

    if (registration.business) {
      await deps.audit.record({
        actorUserId: registration.user.id,
        actorEmail: registration.user.email,
        businessId: registration.business.id,
        action: 'BUSINESS_REGISTERED',
        target: 'business_onboarding',
        sourceIp: request.ip,
        requestId: String(request.id),
      });
    }

    return reply.code(201).send({
      success: true,
      accessToken,
      user: {
        id: registration.user.id,
        email: registration.user.email,
        fullName: registration.user.full_name,
        isPlatformAdmin: registration.user.is_platform_admin,
      },
      business: registration.business,
    });
  });

  app.post('/api/v1/auth/login', async (request) => {
    const body = parseWithSchema(loginBodySchema, request.body, 'body');

    const userRes = await deps.db.query<{
      id: string;
      email: string;
      password_hash: string | null;
      full_name: string;
      is_platform_admin: boolean;
    }>(
      'SELECT id, email, password_hash, full_name, is_platform_admin FROM public.amal_auth_lookup_user_by_email($1)',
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
    const expiresAt = new Date(Date.now() + jwtTtlSeconds * 1000);

    const accessToken = signJwt(
      {
        sub: user.id,
        email: user.email,
        isPlatformAdmin: user.is_platform_admin,
        sessionId,
      },
      jwtSecret,
      jwtIssuer,
      jwtAudience,
      jwtTtlSeconds,
    );

    const tokenHash = crypto.createHash('sha256').update(accessToken).digest('hex');

    await deps.db.withUserTransaction(user.id, (client) =>
      client.query(
        `INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
         VALUES ($1, $2, $3, $4, $5)`,
        [sessionId, user.id, tokenHash, expiresAt, request.ip],
      ),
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

  app.post('/api/v1/auth/google', async (request) => {
    const body = parseWithSchema(googleAuthBodySchema, request.body, 'body');
    const googleProfile = await verifyGoogleIdToken(body.idToken, googleClientId);

    const normalizedEmail = googleProfile.email.toLowerCase().trim();
    const userRes = await deps.db.query<{ id: string; email: string; full_name: string; is_platform_admin: boolean }>(
      'SELECT id, email, full_name, is_platform_admin FROM public.amal_auth_lookup_user_by_email($1)',
      [normalizedEmail],
    );

    let user = userRes.rows[0];
    if (!user) {
      const newUserId = crypto.randomUUID();
      user = await deps.db.withNewUserTransaction(newUserId, async (client) => {
        const insertRes = await client.query<{ id: string; email: string; full_name: string; is_platform_admin: boolean }>(
          `INSERT INTO public.users (id, email, auth_provider, google_sub, full_name, email_verified_at)
           VALUES ($1, $2, 'GOOGLE', $3, $4, now())
           RETURNING id, email, full_name, is_platform_admin`,
          [newUserId, normalizedEmail, googleProfile.sub, googleProfile.name],
        );
        return insertRes.rows[0];
      });
    }

    if (!user) {
      throw new BadRequestError('Failed to authenticate Google user');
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
      jwtSecret,
      jwtIssuer,
      jwtAudience,
      jwtTtlSeconds,
    );
    const tokenHash = crypto.createHash('sha256').update(accessToken).digest('hex');

    await deps.db.withUserTransaction(user.id, (client) =>
      client.query(
        `INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
         VALUES ($1, $2, $3, $4, $5)`,
        [sessionId, user.id, tokenHash, expiresAt, request.ip],
      ),
    );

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

  app.post('/api/v1/auth/password-reset/request', async () => {
    // Do not create undeliverable reset tokens or claim that an email was sent.
    // Enable this endpoint only after a verified email-delivery provider is configured.
    throw new ServiceUnavailableError('Password reset email delivery is not configured; no reset token was issued');
  });

  app.post('/api/v1/auth/password-reset/confirm', async (request) => {
    const body = parseWithSchema(passwordResetConfirmBodySchema, request.body, 'body');
    const tokenHash = crypto.createHash('sha256').update(body.token).digest('hex');

    const tokenRes = await deps.db.query<{
      id: string;
      user_id: string;
      email: string;
      is_platform_admin: boolean;
    }>(
      'SELECT id, user_id, email, is_platform_admin FROM public.amal_auth_lookup_password_reset($1)',
      [tokenHash],
    );

    if (tokenRes.rowCount === 0 || !tokenRes.rows[0]) {
      throw new BadRequestError('Invalid or expired password reset token');
    }

    const resetRecord = tokenRes.rows[0];
    const newPasswordHash = await hashPassword(body.newPassword);

    // Atomically consume the reset token, change the password, and revoke sessions.
    // The conditional UPDATE prevents two concurrent requests from reusing one token.
    await deps.db.withUserTransaction(resetRecord.user_id, async (client) => {
      const consumed = await client.query<{ user_id: string }>(
        `UPDATE public.password_reset_tokens
         SET used_at = now()
         WHERE id = $1 AND user_id = $2 AND used_at IS NULL AND expires_at > now()
         RETURNING user_id`,
        [resetRecord.id, resetRecord.user_id],
      );

      if (consumed.rowCount !== 1) {
        throw new BadRequestError('Invalid or expired password reset token');
      }

      const updatedUser = await client.query(
        `UPDATE public.users
         SET password_hash = $1, updated_at = now()
         WHERE id = $2 AND deleted_at IS NULL`,
        [newPasswordHash, resetRecord.user_id],
      );

      if (updatedUser.rowCount !== 1) {
        throw new BadRequestError('The account is no longer available');
      }

      await client.query(
        `UPDATE public.auth_sessions
         SET revoked_at = now()
         WHERE user_id = $1 AND revoked_at IS NULL`,
        [resetRecord.user_id],
      );
    });

    await deps.audit.record({
      actorUserId: resetRecord.user_id,
      actorEmail: resetRecord.email,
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
      await deps.db.withUserTransaction(principal.userId, (client) =>
        client.query(
          'UPDATE public.auth_sessions SET revoked_at = now() WHERE id = $1 AND user_id = $2',
          [principal.sessionId, principal.userId],
        ),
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

  // Workspace discovery is scoped to the authenticated user and runs under
  // transaction-local identity so memberships/business RLS remains enforced.
  app.get(
    '/api/v1/businesses/me/workspaces',
    { preHandler: [requireAuth] },
    async (request) => {
      const principal = request.principal;
      if (!principal) throw new AuthenticationError('Authenticated principal required');

      const result = await deps.db.withUserTransaction(principal.userId, (client) =>
        client.query<{
          business_id: string;
          name: string;
          slug: string;
          city: string;
          role_code: string;
        }>(
          `SELECT b.id AS business_id, b.name, b.slug, b.city, r.code AS role_code
           FROM public.memberships m
           JOIN public.businesses b ON b.id = m.business_id
           JOIN public.roles r ON r.id = m.role_id
           WHERE m.user_id = $1
             AND m.business_id IS NOT NULL
             AND m.status = 'ACTIVE'
             AND b.deleted_at IS NULL
           ORDER BY b.name ASC, b.id ASC`,
          [principal.userId],
        ),
      );

      return {
        success: true,
        workspaces: result.rows.map((row) => ({
          businessId: row.business_id,
          name: row.name,
          slug: row.slug,
          city: row.city,
          role: row.role_code,
        })),
      };
    },
  );

  // Business Tenant Routes (Fail closed: 401 without Bearer token, never trusts client tenant IDs)
  app.get(
    '/api/v1/businesses/me/profile',
    { preHandler: [requireAuth, requireBusinessEditor] },
    async (request) => {
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const result = await deps.db.withTenantTransaction(
        principal,
        (client) => client.query<{
          id: string;
          name: string;
          slug: string;
          city: string;
          address: string;
          phone: string;
          is_published: boolean;
          opening_hours: string;
          is_open: boolean;
          tagline_en: string;
          tagline_am: string;
          tagline_om: string;
          whatsapp_handle: string | null;
          telegram_handle: string | null;
          direct_telebirr_number: string | null;
          direct_cbe_birr_number: string | null;
          direct_cbe_account: string | null;
        }>(
          `SELECT id, name, slug, city, address, phone, is_published,
                  opening_hours, is_open, tagline_en, tagline_am, tagline_om,
                  whatsapp_handle, telegram_handle,
                  direct_telebirr_number, direct_cbe_birr_number, direct_cbe_account
           FROM public.businesses
           WHERE id = $1 AND deleted_at IS NULL
           LIMIT 1`,
          [tenant.businessId],
        ),
        tenant.businessId,
      );

      const business = result.rows[0];
      if (!business) throw new NotFoundError('Business workspace not found');
      return { success: true, business };
    },
  );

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
      const principal = request.principal;
      if (!principal) {
        throw new AuthenticationError('Authenticated principal required');
      }
      const res = await deps.db.withTenantTransaction(
        principal,
        (client) => client.query(query, values),
        businessId,
      );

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

  // Tenant menu category management. The business ID always comes from verified membership context.
  app.get(
    '/api/v1/businesses/me/categories',
    { preHandler: [requireAuth, requireMenuEditor] },
    async (request) => {
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const result = await deps.db.withTenantTransaction(
        principal,
        (client) => client.query(
          `SELECT id, name_en, name_am, name_om, sort_order, is_visible, created_at, updated_at
           FROM public.product_categories
           WHERE business_id = $1 AND deleted_at IS NULL
           ORDER BY sort_order ASC, name_en ASC`,
          [tenant.businessId],
        ),
        tenant.businessId,
      );
      return { success: true, categories: result.rows };
    },
  );

  app.post(
    '/api/v1/businesses/me/categories',
    { preHandler: [requireAuth, requireBusinessEditor] },
    async (request, reply) => {
      const body = parseWithSchema(createCategoryBodySchema, request.body, 'body');
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const result = await deps.db.withTenantTransaction(
        principal,
        (client) => client.query(
          `INSERT INTO public.product_categories
             (business_id, name_en, name_am, name_om, sort_order, is_visible)
           VALUES ($1, $2, $3, $4, $5, $6)
           RETURNING id, name_en, name_am, name_om, sort_order, is_visible`,
          [
            tenant.businessId,
            body.nameEn,
            body.nameAm ?? '',
            body.nameOm ?? '',
            body.sortOrder ?? 0,
            body.isVisible ?? true,
          ],
        ),
        tenant.businessId,
      );
      const category = result.rows[0];
      if (!category) throw new ServiceUnavailableError('Category creation did not return a database record');

      await deps.audit.record({
        actorUserId: principal.userId,
        actorEmail: principal.email,
        businessId: tenant.businessId,
        action: 'MENU_CATEGORY_CREATED',
        target: String(category.id),
        sourceIp: request.ip,
        requestId: String(request.id),
      });
      return reply.code(201).send({ success: true, category });
    },
  );

  app.patch(
    '/api/v1/businesses/me/categories/:categoryId',
    { preHandler: [requireAuth, requireBusinessEditor] },
    async (request) => {
      const { categoryId } = parseWithSchema(uuidParamSchema('categoryId'), request.params, 'params');
      const body = parseWithSchema(updateCategoryBodySchema, request.body, 'body');
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const mapping: Record<string, keyof typeof body> = {
        name_en: 'nameEn',
        name_am: 'nameAm',
        name_om: 'nameOm',
        sort_order: 'sortOrder',
        is_visible: 'isVisible',
      };
      const updates: string[] = [];
      const values: unknown[] = [];
      for (const [column, key] of Object.entries(mapping)) {
        if (body[key] !== undefined) {
          updates.push(`${column} = ${values.length + 1}`);
          values.push(body[key]);
        }
      }
      updates.push('updated_at = now()');
      values.push(categoryId, tenant.businessId);

      const result = await deps.db.withTenantTransaction(
        principal,
        (client) => client.query(
          `UPDATE public.product_categories
           SET ${updates.join(', ')}
           WHERE id = ${values.length - 1}
             AND business_id = ${values.length}
             AND deleted_at IS NULL
           RETURNING id, name_en, name_am, name_om, sort_order, is_visible`,
          values,
        ),
        tenant.businessId,
      );
      const category = result.rows[0];
      if (!category) throw new NotFoundError('Menu category not found');

      await deps.audit.record({
        actorUserId: principal.userId,
        actorEmail: principal.email,
        businessId: tenant.businessId,
        action: 'MENU_CATEGORY_UPDATED',
        target: categoryId!,
        sourceIp: request.ip,
        requestId: String(request.id),
      });
      return { success: true, category };
    },
  );

  app.delete(
    '/api/v1/businesses/me/categories/:categoryId',
    { preHandler: [requireAuth, requireBusinessEditor] },
    async (request) => {
      const { categoryId } = parseWithSchema(uuidParamSchema('categoryId'), request.params, 'params');
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const result = await deps.db.withTenantTransaction(
        principal,
        (client) => client.query(
          `UPDATE public.product_categories
           SET deleted_at = now(), is_visible = FALSE, updated_at = now()
           WHERE id = $1 AND business_id = $2 AND deleted_at IS NULL
           RETURNING id`,
          [categoryId, tenant.businessId],
        ),
        tenant.businessId,
      );
      if (result.rowCount !== 1) throw new NotFoundError('Menu category not found');

      await deps.audit.record({
        actorUserId: principal.userId,
        actorEmail: principal.email,
        businessId: tenant.businessId,
        action: 'MENU_CATEGORY_DELETED',
        target: categoryId!,
        sourceIp: request.ip,
        requestId: String(request.id),
      });
      return { success: true, deleted: true };
    },
  );

  // Tenant menu product management. Every query is constrained by verified business context.
  app.get(
    '/api/v1/businesses/me/products',
    { preHandler: [requireAuth, requireMenuEditor] },
    async (request) => {
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const result = await deps.db.withTenantTransaction(
        principal,
        (client) => client.query(
          `SELECT
             p.id, p.category_id, c.name_en AS category_name_en,
             p.name_en, p.name_am, p.name_om,
             p.description_en, p.description_am, p.description_om,
             p.ingredients_text, p.variants_text,
             p.price_etb_cents::TEXT AS price_etb_cents,
             p.dietary_tag, p.is_available, p.sort_order,
             media.cdn_url AS primary_image_url,
             p.created_at, p.updated_at
           FROM public.products p
           JOIN public.product_categories c
             ON c.id = p.category_id AND c.business_id = p.business_id
           LEFT JOIN LATERAL (
             SELECT pm.cdn_url
             FROM public.product_media pm
             WHERE pm.business_id = p.business_id
               AND pm.product_id = p.id
               AND pm.is_primary = TRUE
             ORDER BY pm.created_at DESC
             LIMIT 1
           ) media ON TRUE
           WHERE p.business_id = $1 AND p.deleted_at IS NULL
           ORDER BY p.sort_order ASC, p.name_en ASC
           LIMIT 500`,
          [tenant.businessId],
        ),
        tenant.businessId,
      );
      return { success: true, products: result.rows };
    },
  );

  app.post(
    '/api/v1/businesses/me/products',
    { preHandler: [requireAuth, requireMenuEditor] },
    async (request, reply) => {
      const body = parseWithSchema(createProductBodySchema, request.body, 'body');
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const result = await deps.db.withTenantTransaction(
        principal,
        async (client) => {
          const category = await client.query(
            `SELECT id FROM public.product_categories
             WHERE id = $1 AND business_id = $2 AND deleted_at IS NULL`,
            [body.categoryId, tenant.businessId],
          );
          if (category.rowCount !== 1) {
            throw new BadRequestError('Selected category does not belong to this business');
          }

          return client.query(
            `INSERT INTO public.products
               (business_id, category_id, name_en, name_am, name_om,
                description_en, description_am, description_om,
                ingredients_text, variants_text, price_etb_cents,
                dietary_tag, is_available, sort_order)
             VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, $13, $14)
             RETURNING id, category_id, name_en, name_am, name_om,
                       description_en, description_am, description_om,
                       ingredients_text, variants_text, price_etb_cents::TEXT AS price_etb_cents,
                       dietary_tag, is_available, sort_order`,
            [
              tenant.businessId,
              body.categoryId,
              body.nameEn,
              body.nameAm ?? '',
              body.nameOm ?? '',
              body.descriptionEn ?? '',
              body.descriptionAm ?? '',
              body.descriptionOm ?? '',
              body.ingredientsText ?? '',
              body.variantsText ?? null,
              body.priceEtbCents,
              body.dietaryTag ?? 'NONE',
              body.isAvailable ?? true,
              body.sortOrder ?? 0,
            ],
          );
        },
        tenant.businessId,
      );
      const product = result.rows[0];
      if (!product) throw new ServiceUnavailableError('Product creation did not return a database record');

      await deps.audit.record({
        actorUserId: principal.userId,
        actorEmail: principal.email,
        businessId: tenant.businessId,
        action: 'MENU_PRODUCT_CREATED',
        target: String(product.id),
        sourceIp: request.ip,
        requestId: String(request.id),
      });
      return reply.code(201).send({ success: true, product });
    },
  );

  app.patch(
    '/api/v1/businesses/me/products/:productId',
    { preHandler: [requireAuth, requireMenuEditor] },
    async (request) => {
      const { productId } = parseWithSchema(uuidParamSchema('productId'), request.params, 'params');
      const body = parseWithSchema(updateProductBodySchema, request.body, 'body');
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const result = await deps.db.withTenantTransaction(
        principal,
        async (client) => {
          if (body.categoryId) {
            const category = await client.query(
              `SELECT id FROM public.product_categories
               WHERE id = $1 AND business_id = $2 AND deleted_at IS NULL`,
              [body.categoryId, tenant.businessId],
            );
            if (category.rowCount !== 1) {
              throw new BadRequestError('Selected category does not belong to this business');
            }
          }

          const mapping: Record<string, keyof typeof body> = {
            category_id: 'categoryId',
            name_en: 'nameEn',
            name_am: 'nameAm',
            name_om: 'nameOm',
            description_en: 'descriptionEn',
            description_am: 'descriptionAm',
            description_om: 'descriptionOm',
            ingredients_text: 'ingredientsText',
            variants_text: 'variantsText',
            price_etb_cents: 'priceEtbCents',
            dietary_tag: 'dietaryTag',
            is_available: 'isAvailable',
            sort_order: 'sortOrder',
          };
          const updates: string[] = [];
          const values: unknown[] = [];
          for (const [column, key] of Object.entries(mapping)) {
            if (body[key] !== undefined) {
              updates.push(`${column} = ${values.length + 1}`);
              values.push(body[key]);
            }
          }
          updates.push('updated_at = now()');
          values.push(productId, tenant.businessId);

          return client.query(
            `UPDATE public.products
             SET ${updates.join(', ')}
             WHERE id = ${values.length - 1}
               AND business_id = ${values.length}
               AND deleted_at IS NULL
             RETURNING id, category_id, name_en, name_am, name_om,
                       description_en, description_am, description_om,
                       ingredients_text, variants_text, price_etb_cents::TEXT AS price_etb_cents,
                       dietary_tag, is_available, sort_order`,
            values,
          );
        },
        tenant.businessId,
      );
      const product = result.rows[0];
      if (!product) throw new NotFoundError('Menu product not found');

      await deps.audit.record({
        actorUserId: principal.userId,
        actorEmail: principal.email,
        businessId: tenant.businessId,
        action: 'MENU_PRODUCT_UPDATED',
        target: productId!,
        sourceIp: request.ip,
        requestId: String(request.id),
      });
      return { success: true, product };
    },
  );

  app.delete(
    '/api/v1/businesses/me/products/:productId',
    { preHandler: [requireAuth, requireMenuEditor] },
    async (request) => {
      const { productId } = parseWithSchema(uuidParamSchema('productId'), request.params, 'params');
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const result = await deps.db.withTenantTransaction(
        principal,
        (client) => client.query(
          `UPDATE public.products
           SET deleted_at = now(), is_available = FALSE, updated_at = now()
           WHERE id = $1 AND business_id = $2 AND deleted_at IS NULL
           RETURNING id`,
          [productId, tenant.businessId],
        ),
        tenant.businessId,
      );
      if (result.rowCount !== 1) throw new NotFoundError('Menu product not found');

      await deps.audit.record({
        actorUserId: principal.userId,
        actorEmail: principal.email,
        businessId: tenant.businessId,
        action: 'MENU_PRODUCT_DELETED',
        target: productId!,
        sourceIp: request.ip,
        requestId: String(request.id),
      });
      return { success: true, deleted: true };
    },
  );

  app.post(
    '/api/v1/businesses/me/publish',
    { preHandler: [requireAuth, requireBusinessOwner] },
    async (request) => {
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const published = await deps.db.withTenantTransaction(
        principal,
        async (client) => {
          const menuCounts = await client.query<{
            category_count: number;
            product_count: number;
          }>(
            `SELECT
               count(DISTINCT c.id)::INT AS category_count,
               count(p.id)::INT AS product_count
             FROM public.product_categories c
             LEFT JOIN public.products p
               ON p.category_id = c.id
              AND p.business_id = c.business_id
              AND p.deleted_at IS NULL
              AND p.is_available = TRUE
             WHERE c.business_id = $1
               AND c.deleted_at IS NULL
               AND c.is_visible = TRUE`,
            [tenant.businessId],
          );
          const counts = menuCounts.rows[0];
          if (!counts || counts.category_count < 1 || counts.product_count < 1) {
            throw new BadRequestError('Add at least one visible category and one available product before publishing your menu');
          }

          const result = await client.query<{
            id: string;
            slug: string;
            is_published: boolean;
          }>(
            `UPDATE public.businesses
             SET is_published = TRUE, updated_at = now()
             WHERE id = $1 AND deleted_at IS NULL
             RETURNING id, slug, is_published`,
            [tenant.businessId],
          );
          const business = result.rows[0];
          if (!business) throw new NotFoundError('Business not found');
          return business;
        },
        tenant.businessId,
      );

      await deps.audit.record({
        actorUserId: principal.userId,
        actorEmail: principal.email,
        businessId: tenant.businessId,
        action: 'BUSINESS_MENU_PUBLISHED',
        target: published.slug,
        sourceIp: request.ip,
        requestId: String(request.id),
      });

      return {
        success: true,
        business: published,
        publicUrl: `https://amal.et/m/${published.slug}`,
      };
    },
  );

  app.get(
    '/api/v1/businesses/me/qr',
    { preHandler: [requireAuth, requireBusinessOwner] },
    async (request) => {
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const qr = await deps.db.withTenantTransaction(
        principal,
        async (client) => {
          const businessResult = await client.query<{
            slug: string;
            is_published: boolean;
          }>(
            'SELECT slug, is_published FROM public.businesses WHERE id = $1 AND deleted_at IS NULL',
            [tenant.businessId],
          );
          const business = businessResult.rows[0];
          if (!business) throw new NotFoundError('Business not found');
          if (!business.is_published) {
            throw new BadRequestError('Publish the digital menu before creating its QR record');
          }

          const publicUrl = `https://amal.et/m/${business.slug}`;
          const existing = await client.query<{
            id: string;
            public_url: string;
            label: string;
            template_style: string;
            total_scans: string;
          }>(
            `SELECT id, public_url, label, template_style, total_scans::TEXT AS total_scans
             FROM public.qr_records
             WHERE business_id = $1 AND branch_id IS NULL
             ORDER BY created_at DESC
             LIMIT 1`,
            [tenant.businessId],
          );
          if (existing.rows[0]) {
            if (existing.rows[0].public_url !== publicUrl) {
              const updated = await client.query(
                `UPDATE public.qr_records SET public_url = $1
                 WHERE id = $2 AND business_id = $3
                 RETURNING id, public_url, label, template_style, total_scans::TEXT AS total_scans`,
                [publicUrl, existing.rows[0].id, tenant.businessId],
              );
              return updated.rows[0];
            }
            return existing.rows[0];
          }

          const created = await client.query(
            `INSERT INTO public.qr_records (business_id, public_url, label, template_style)
             VALUES ($1, $2, 'Main Menu QR', 'A4_POSTER')
             ON CONFLICT (business_id) WHERE branch_id IS NULL DO NOTHING
             RETURNING id, public_url, label, template_style, total_scans::TEXT AS total_scans`,
            [tenant.businessId, publicUrl],
          );
          if (created.rows[0]) return created.rows[0];

          // A concurrent request may have inserted the primary QR after our first lookup.
          const raced = await client.query(
            `SELECT id, public_url, label, template_style, total_scans::TEXT AS total_scans
             FROM public.qr_records
             WHERE business_id = $1 AND branch_id IS NULL
             ORDER BY created_at DESC
             LIMIT 1`,
            [tenant.businessId],
          );
          return raced.rows[0];
        },
        tenant.businessId,
      );

      if (!qr) throw new ServiceUnavailableError('QR record could not be created');
      return {
        success: true,
        qr: {
          ...qr,
          payload: qr.public_url,
          encoding: 'SVG',
          svgUrl: '/api/v1/businesses/me/qr.svg',
        },
      };
    },
  );

  app.get(
    '/api/v1/businesses/me/qr.svg',
    { preHandler: [requireAuth, requireBusinessOwner] },
    async (request, reply) => {
      const principal = request.principal;
      const tenant = request.tenant;
      if (!principal) throw new AuthenticationError('Authenticated principal required');
      if (!tenant) throw new ForbiddenError('Tenant context required');

      const businessResult = await deps.db.withTenantTransaction(
        principal,
        (client) => client.query<{ slug: string; is_published: boolean }>(
          'SELECT slug, is_published FROM public.businesses WHERE id = $1 AND deleted_at IS NULL',
          [tenant.businessId],
        ),
        tenant.businessId,
      );
      const business = businessResult.rows[0];
      if (!business) throw new NotFoundError('Business not found');
      if (!business.is_published) {
        throw new BadRequestError('Publish the digital menu before downloading its QR code');
      }

      const publicUrl = `https://amal.et/m/${business.slug}`;
      const svg = createQrSvg(publicUrl);
      return reply
        .type('image/svg+xml; charset=utf-8')
        .header('Content-Disposition', 'inline; filename="amal-menu-qr.svg"')
        .header('Cache-Control', 'private, no-store')
        .header('X-Content-Type-Options', 'nosniff')
        .send(svg);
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

  app.get('/api/v1/admin/tenants', { preHandler: [requireAuth, requireAdmin] }, async () => {
    throw new NotImplementedError('Admin tenant directory will be activated in Phase 4.2/5');
  });

  app.post('/api/v1/admin/payments/reviews/:submissionId', { preHandler: [requireAuth, requireAdmin] }, async (request) => {
    parseWithSchema(uuidParamSchema('submissionId'), request.params, 'params');
    throw new NotImplementedError('Manual payment review will be activated in Phase 4.2/5');
  });
}
