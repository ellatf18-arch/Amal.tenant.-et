import type { FastifyInstance } from 'fastify';
import type { AppConfig } from '../../config/env.js';
import type { DatabasePool } from '../../db/pool.js';
import { ServiceUnavailableError } from '../../errors/appError.js';

export function registerHealthRoutes(
  app: FastifyInstance,
  config: AppConfig,
  db: DatabasePool,
  startedAtMs: number,
): void {
  const buildHealthPayload = async () => {
    const dbHealth = await db.checkHealth();
    const overallStatus =
      dbHealth.status === 'unreachable' || (config.database.required && dbHealth.status !== 'connected')
        ? 'degraded'
        : 'ok';

    return {
      status: overallStatus,
      service: 'amal-backend',
      version: '1.0.0',
      phase: '4.1-foundation',
      environment: config.nodeEnv,
      uptimeSeconds: Math.floor((Date.now() - startedAtMs) / 1000),
      database: {
        status: dbHealth.status,
        configured: dbHealth.configured,
        required: dbHealth.required,
        latencyMs: dbHealth.latencyMs,
      },
      timestamp: new Date().toISOString(),
    };
  };

  app.get('/health', async () => buildHealthPayload());
  app.get('/api/v1/health', async () => buildHealthPayload());

  app.get('/health/live', async () => ({
    status: 'alive',
    service: 'amal-backend',
    uptimeSeconds: Math.floor((Date.now() - startedAtMs) / 1000),
    timestamp: new Date().toISOString(),
  }));

  app.get('/health/ready', async () => {
    const payload = await buildHealthPayload();
    if (payload.database.status === 'unreachable') {
      throw new ServiceUnavailableError('Database readiness check failed');
    }
    if (config.database.required && payload.database.status !== 'connected') {
      throw new ServiceUnavailableError('Required database is not connected');
    }
    return payload;
  });
}
