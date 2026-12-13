import assert from 'node:assert/strict';
import test from 'node:test';
import { ConfigValidationError, loadConfig, redactDatabaseUrl } from '../src/config/env.js';

test('loadConfig provides safe development defaults without requiring DB credentials', () => {
  const cfg = loadConfig({ NODE_ENV: 'development' });
  assert.equal(cfg.nodeEnv, 'development');
  assert.equal(cfg.port, 3000);
  assert.equal(cfg.database.url, null);
  assert.equal(cfg.database.required, false);
  assert.deepEqual(cfg.corsAllowedOrigins, ['https://amal.et', 'http://localhost:5173']);
});

test('loadConfig requires DATABASE_URL in production or when DB_REQUIRED=true', () => {
  assert.throws(
    () => loadConfig({ NODE_ENV: 'production', CORS_ALLOWED_ORIGINS: 'https://amal.et' }),
    (err: unknown) => err instanceof ConfigValidationError && err.message.includes('DATABASE_URL'),
  );

  assert.throws(
    () => loadConfig({ NODE_ENV: 'development', DB_REQUIRED: 'true' }),
    (err: unknown) => err instanceof ConfigValidationError && err.message.includes('DATABASE_URL'),
  );
});

test('loadConfig rejects wildcard CORS and insecure production CORS origins', () => {
  assert.throws(
    () => loadConfig({ NODE_ENV: 'development', CORS_ALLOWED_ORIGINS: '*' }),
    (err: unknown) => err instanceof ConfigValidationError && err.message.includes('Wildcard'),
  );

  assert.throws(
    () =>
      loadConfig({
        NODE_ENV: 'production',
        DATABASE_URL: 'postgresql://user:pass@ep-demo.neon.tech/amal?sslmode=require',
        CORS_ALLOWED_ORIGINS: 'http://amal.et',
      }),
    (err: unknown) => err instanceof ConfigValidationError && err.message.includes('Insecure http://'),
  );
});

test('loadConfig prohibits disabled SSL for production or remote hosts and validates JWT secret length', () => {
  assert.throws(
    () =>
      loadConfig({
        NODE_ENV: 'development',
        DATABASE_URL: 'postgresql://user:pass@ep-demo.neon.tech/amal',
        DB_SSL_MODE: 'disable',
      }),
    (err: unknown) => err instanceof ConfigValidationError && err.message.includes('DB_SSL_MODE=disable'),
  );

  assert.throws(
    () =>
      loadConfig({
        NODE_ENV: 'development',
        JWT_ACCESS_SECRET: 'short',
      }),
    (err: unknown) => err instanceof ConfigValidationError && err.message.includes('JWT_ACCESS_SECRET'),
  );
});

test('redactDatabaseUrl strips username and password from postgres URLs', () => {
  assert.equal(redactDatabaseUrl(null), '<unconfigured>');
  const redacted = redactDatabaseUrl('postgresql://amal_user:SuperSecretPass@db.neon.tech:5432/amal?sslmode=require');
  assert.equal(redacted.includes('SuperSecretPass'), false);
  assert.equal(redacted.includes('amal_user'), false);
  assert.match(redacted, /db\.neon\.tech:5432\/amal/);
});
