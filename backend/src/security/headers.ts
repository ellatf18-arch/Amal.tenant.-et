import type { FastifyInstance } from 'fastify';
import type { AppConfig } from '../config/env.js';

const NO_STORE_PREFIXES = ['/api/v1/auth/', '/api/v1/admin/', '/api/v1/businesses/me'];

export function registerSecurityHeaders(app: FastifyInstance, config: AppConfig): void {
  app.addHook('onSend', async (request, reply, payload) => {
    void reply.removeHeader('X-Powered-By');
    void reply.header('X-Content-Type-Options', 'nosniff');
    void reply.header('Referrer-Policy', 'no-referrer');
    void reply.header('Content-Security-Policy', "default-src 'none'; frame-ancestors 'none'");
    void reply.header('Permissions-Policy', 'camera=(), microphone=(), geolocation=()');
    void reply.header('Cross-Origin-Resource-Policy', 'same-site');
    void reply.header('X-Permitted-Cross-Domain-Policies', 'none');

    if (config.nodeEnv === 'production') {
      void reply.header('Strict-Transport-Security', 'max-age=31536000; includeSubDomains');
    }

    const urlPath = request.url.split('?')[0] ?? request.url;
    if (NO_STORE_PREFIXES.some((prefix) => urlPath.startsWith(prefix))) {
      void reply.header('Cache-Control', 'no-store');
      void reply.header('Pragma', 'no-cache');
    }

    return payload;
  });
}
