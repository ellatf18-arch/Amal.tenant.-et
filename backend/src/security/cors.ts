import type { FastifyInstance } from 'fastify';
import type { AppConfig } from '../config/env.js';
import { ForbiddenError } from '../errors/appError.js';

const ALLOWED_METHODS = 'GET, POST, PATCH, PUT, DELETE, OPTIONS';
const ALLOWED_HEADERS = 'Content-Type, Authorization, X-Request-Id, X-AMAL-BUSINESS-ID, Idempotency-Key';

export function registerCorsPolicy(app: FastifyInstance, config: AppConfig): void {
  const allowSet = new Set(config.corsAllowedOrigins);

  app.addHook('onRequest', async (request, reply) => {
    void reply.header('Vary', 'Origin');

    const rawOrigin = request.headers.origin;
    if (!rawOrigin) {
      // Non-browser native clients (Android Retrofit, curl) omit Origin.
      return;
    }

    const normalizedOrigin = rawOrigin.trim();
    const isAllowed = allowSet.has(normalizedOrigin);

    if (!isAllowed) {
      if (request.method === 'OPTIONS') {
        throw new ForbiddenError('Origin is not permitted by CORS policy');
      }
      return;
    }

    void reply.header('Access-Control-Allow-Origin', normalizedOrigin);
    void reply.header('Access-Control-Allow-Methods', ALLOWED_METHODS);
    void reply.header('Access-Control-Allow-Headers', ALLOWED_HEADERS);
    void reply.header('Access-Control-Expose-Headers', 'X-Request-Id, X-RateLimit-Limit, X-RateLimit-Remaining, X-RateLimit-Reset, Retry-After');
    void reply.header('Access-Control-Max-Age', '600');

    if (request.method === 'OPTIONS') {
      return reply.status(204).send();
    }
  });
}
