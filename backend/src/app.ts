import Fastify, { type FastifyInstance } from 'fastify';
import type { AppConfig } from './config/env.js';
import { PostgresDatabasePool, type DatabasePool, type PgPoolLike } from './db/pool.js';
import { buildErrorHandler, NotFoundError } from './errors/appError.js';
import { registerHealthRoutes } from './http/routes/health.js';
import { registerV1Routes } from './http/routes/v1/index.js';
import { createStructuredLogger, FASTIFY_REDACT_PATHS, type StructuredLogger } from './logging/logger.js';
import { FoundationAuditService, type AuditService } from './security/audit.js';
import type { AuthTokenVerifier, TenantMembershipResolver } from './security/authContext.js';
import type { GoogleOAuth2ClientFactory } from './security/authVerifier.js';
import { registerCorsPolicy } from './security/cors.js';
import type { EmailDeliveryService } from './security/emailDelivery.js';
import { registerSecurityHeaders } from './security/headers.js';
import { InMemoryRateLimitStore, registerRateLimiting, type RateLimitStore } from './security/rateLimiter.js';
import { registerRequestIdHook, resolveRequestId } from './security/requestId.js';

export interface BuildAppOptions {
  config: AppConfig;
  db?: DatabasePool;
  pgPool?: PgPoolLike | null;
  logger?: StructuredLogger;
  rateLimitStore?: RateLimitStore;
  nowProvider?: () => number;
  auditService?: AuditService;
  authVerifier?: AuthTokenVerifier;
  tenantResolver?: TenantMembershipResolver;
  emailDeliveryService?: EmailDeliveryService;
  googleClientFactory?: GoogleOAuth2ClientFactory;
  jwtSecret?: string | null;
  googleClientId?: string | null;
  enableFastifyLogger?: boolean;
}

export interface AmalBackendInstance {
  app: FastifyInstance;
  db: DatabasePool;
  logger: StructuredLogger;
}

export function buildApp(options: BuildAppOptions): AmalBackendInstance {
  const { config } = options;
  const startedAtMs = Date.now();
  const logger = options.logger ?? createStructuredLogger(config.logLevel);
  const db = options.db ?? new PostgresDatabasePool(config.database, logger, options.pgPool);
  const audit = options.auditService ?? new FoundationAuditService(logger, db);

  const app = Fastify({
    trustProxy: config.trustProxy,
    bodyLimit: config.bodyLimitBytes,
    genReqId: (req) => resolveRequestId(req.headers['x-request-id']),
    logger:
      options.enableFastifyLogger ?? config.nodeEnv !== 'test'
        ? {
            level: config.logLevel,
            redact: {
              paths: FASTIFY_REDACT_PATHS,
              censor: '[REDACTED]',
            },
          }
        : false,
  });

  app.setErrorHandler(buildErrorHandler());
  app.setNotFoundHandler((request, _reply) => {
    throw new NotFoundError(`Route ${request.method} ${request.url.split('?')[0]} not found`);
  });

  registerRequestIdHook(app);
  registerSecurityHeaders(app, config);
  registerCorsPolicy(app, config);
  registerRateLimiting(app, config, options.rateLimitStore ?? new InMemoryRateLimitStore(), options.nowProvider);

  const resolvedJwtSecret = options.jwtSecret !== undefined ? options.jwtSecret : config.auth.jwtAccessSecret;
  const resolvedGoogleClientId =
    options.googleClientId !== undefined ? options.googleClientId : config.auth.googleClientId;

  registerHealthRoutes(app, config, db, startedAtMs);
  registerV1Routes(app, {
    db,
    jwtSecret: resolvedJwtSecret,
    jwtIssuer: config.auth.jwtIssuer,
    jwtAudience: config.auth.jwtAudience,
    jwtTtlSeconds: config.auth.jwtTtlSeconds,
    googleClientId: resolvedGoogleClientId,
    audit,
    ...(options.authVerifier ? { authVerifier: options.authVerifier } : {}),
    ...(options.tenantResolver ? { tenantResolver: options.tenantResolver } : {}),
    ...(options.emailDeliveryService ? { emailDeliveryService: options.emailDeliveryService } : {}),
    ...(options.googleClientFactory ? { googleClientFactory: options.googleClientFactory } : {}),
  });

  app.addHook('onClose', async () => {
    await db.close();
  });

  return { app, db, logger };
}
