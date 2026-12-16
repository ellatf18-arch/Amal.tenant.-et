import { z } from 'zod';

const NODE_ENV_VALUES = ['development', 'test', 'production'] as const;
const LOG_LEVEL_VALUES = ['fatal', 'error', 'warn', 'info', 'debug', 'silent'] as const;
const DB_SSL_MODE_VALUES = ['disable', 'require', 'verify-full'] as const;

const booleanFromEnv = z
  .union([z.boolean(), z.string()])
  .transform((val, ctx) => {
    if (typeof val === 'boolean') return val;
    const normalized = val.trim().toLowerCase();
    if (normalized === 'true' || normalized === '1' || normalized === 'yes') return true;
    if (normalized === 'false' || normalized === '0' || normalized === 'no' || normalized === '') return false;
    ctx.addIssue({
      code: z.ZodIssueCode.custom,
      message: `Invalid boolean value "${val}"`,
    });
    return z.NEVER;
  });

const rawEnvSchema = z.object({
  NODE_ENV: z.enum(NODE_ENV_VALUES).default('development'),
  HOST: z.string().trim().min(1).default('127.0.0.1'),
  PORT: z.coerce.number().int().min(0).max(65535).default(3000),
  LOG_LEVEL: z.enum(LOG_LEVEL_VALUES).default('info'),
  TRUST_PROXY: booleanFromEnv.default(false),

  DATABASE_URL: z.string().trim().optional().default(''),
  DB_REQUIRED: booleanFromEnv.default(false),
  DB_SSL_MODE: z.enum(DB_SSL_MODE_VALUES).default('require'),
  DB_POOL_MAX: z.coerce.number().int().min(1).max(100).default(10),
  DB_CONNECT_TIMEOUT_MS: z.coerce.number().int().min(500).max(60000).default(5000),
  DB_STATEMENT_TIMEOUT_MS: z.coerce.number().int().min(500).max(120000).default(10000),

  CORS_ALLOWED_ORIGINS: z.string().trim().default('https://amal.et,http://localhost:5173'),

  RATE_LIMIT_WINDOW_MS: z.coerce.number().int().min(1000).max(3600000).default(60000),
  RATE_LIMIT_MAX: z.coerce.number().int().min(1).max(10000).default(120),
  RATE_LIMIT_AUTH_MAX: z.coerce.number().int().min(1).max(1000).default(15),
  BODY_LIMIT_BYTES: z.coerce.number().int().min(1024).max(10 * 1024 * 1024).default(1048576),

  JWT_ISSUER: z.string().trim().url().default('https://api.amal.et'),
  JWT_AUDIENCE: z.string().trim().min(1).default('amal-platform'),
  JWT_ACCESS_SECRET: z.string().optional().default(''),
  JWT_TTL_SECONDS: z.coerce.number().int().min(60).max(86400).default(900),
  GOOGLE_CLIENT_ID: z.string().trim().optional().default(''),
});

export interface AppConfig {
  nodeEnv: 'development' | 'test' | 'production';
  host: string;
  port: number;
  logLevel: 'fatal' | 'error' | 'warn' | 'info' | 'debug' | 'silent';
  trustProxy: boolean;
  database: {
    url: string | null;
    required: boolean;
    sslMode: 'disable' | 'require' | 'verify-full';
    poolMax: number;
    connectTimeoutMs: number;
    statementTimeoutMs: number;
  };
  corsAllowedOrigins: readonly string[];
  rateLimit: {
    windowMs: number;
    maxRequests: number;
    authMaxRequests: number;
  };
  bodyLimitBytes: number;
  auth: {
    jwtIssuer: string;
    jwtAudience: string;
    jwtAccessSecret: string | null;
    jwtAccessSecretConfigured: boolean;
    jwtTtlSeconds: number;
    googleClientId: string | null;
  };
}

export class ConfigValidationError extends Error {
  public readonly issues: ReadonlyArray<{ path: string; message: string }>;

  constructor(issues: ReadonlyArray<{ path: string; message: string }>) {
    const summary = issues.map((i) => `${i.path}: ${i.message}`).join('; ');
    super(`Invalid backend environment configuration: ${summary}`);
    this.name = 'ConfigValidationError';
    this.issues = issues;
  }
}

export function redactDatabaseUrl(rawUrl: string | null | undefined): string {
  if (!rawUrl || rawUrl.trim() === '') return '<unconfigured>';
  try {
    const parsed = new URL(rawUrl);
    if (parsed.password) parsed.password = '***';
    if (parsed.username) parsed.username = '***';
    return parsed.toString();
  } catch {
    return '<invalid-connection-string>';
  }
}

function parseOrigins(rawOrigins: string): { origins: string[]; invalid: string[] } {
  const tokens = rawOrigins
    .split(',')
    .map((item) => item.trim())
    .filter((item) => item.length > 0);

  const origins: string[] = [];
  const invalid: string[] = [];

  for (const token of tokens) {
    if (token === '*') {
      invalid.push('Wildcard "*" is prohibited in CORS_ALLOWED_ORIGINS');
      continue;
    }
    try {
      const parsed = new URL(token);
      if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
        invalid.push(`Unsupported CORS origin protocol for "${token}"`);
        continue;
      }
      if (parsed.pathname !== '/' || parsed.search || parsed.hash) {
        invalid.push(`CORS origin "${token}" must not include path, query, or hash`);
        continue;
      }
      origins.push(parsed.origin);
    } catch {
      invalid.push(`Invalid CORS origin URL "${token}"`);
    }
  }

  return { origins: [...new Set(origins)], invalid };
}

export function loadConfig(envSource: Record<string, string | undefined> = process.env): AppConfig {
  const parsed = rawEnvSchema.safeParse(envSource);
  if (!parsed.success) {
    throw new ConfigValidationError(
      parsed.error.issues.map((issue) => ({
        path: issue.path.join('.') || 'env',
        message: issue.message,
      })),
    );
  }

  const data = parsed.data;
  const issues: Array<{ path: string; message: string }> = [];

  const isProd = data.NODE_ENV === 'production';
  const dbRequired = data.DB_REQUIRED || isProd;
  const dbUrl = data.DATABASE_URL.length > 0 ? data.DATABASE_URL : null;

  if (dbRequired && !dbUrl) {
    issues.push({
      path: 'DATABASE_URL',
      message: 'DATABASE_URL is required when DB_REQUIRED=true or NODE_ENV=production',
    });
  }

  if (dbUrl) {
    try {
      const u = new URL(dbUrl);
      if (u.protocol !== 'postgres:' && u.protocol !== 'postgresql:') {
        issues.push({
          path: 'DATABASE_URL',
          message: 'DATABASE_URL must use postgres:// or postgresql:// scheme',
        });
      }
      const isLocalHost = u.hostname === 'localhost' || u.hostname === '127.0.0.1' || u.hostname === '::1';
      if (isProd && data.DB_SSL_MODE === 'disable') {
        issues.push({
          path: 'DB_SSL_MODE',
          message: 'DB_SSL_MODE=disable is prohibited in production',
        });
      }
      if (!isLocalHost && data.DB_SSL_MODE === 'disable') {
        issues.push({
          path: 'DB_SSL_MODE',
          message: 'DB_SSL_MODE=disable is only permitted for localhost connections',
        });
      }
    } catch {
      issues.push({
        path: 'DATABASE_URL',
        message: 'DATABASE_URL must be a valid PostgreSQL connection URL',
      });
    }
  }

  const { origins, invalid } = parseOrigins(data.CORS_ALLOWED_ORIGINS);
  for (const err of invalid) {
    issues.push({ path: 'CORS_ALLOWED_ORIGINS', message: err });
  }
  if (isProd && origins.length === 0) {
    issues.push({
      path: 'CORS_ALLOWED_ORIGINS',
      message: 'At least one explicit origin is required in production',
    });
  }
  if (isProd && origins.some((o) => o.startsWith('http://'))) {
    issues.push({
      path: 'CORS_ALLOWED_ORIGINS',
      message: 'Insecure http:// origins are prohibited in production CORS_ALLOWED_ORIGINS',
    });
  }

  if (isProd && data.JWT_ACCESS_SECRET.length < 32) {
    issues.push({
      path: 'JWT_ACCESS_SECRET',
      message: 'JWT_ACCESS_SECRET of at least 32 characters is strictly required in production',
    });
  } else if (data.JWT_ACCESS_SECRET.length > 0 && data.JWT_ACCESS_SECRET.length < 32) {
    issues.push({
      path: 'JWT_ACCESS_SECRET',
      message: 'JWT_ACCESS_SECRET must be at least 32 characters when provided',
    });
  }

  if (issues.length > 0) {
    throw new ConfigValidationError(issues);
  }

  return Object.freeze({
    nodeEnv: data.NODE_ENV,
    host: data.HOST,
    port: data.PORT,
    logLevel: data.LOG_LEVEL,
    trustProxy: data.TRUST_PROXY,
    database: Object.freeze({
      url: dbUrl,
      required: dbRequired,
      sslMode: data.DB_SSL_MODE,
      poolMax: data.DB_POOL_MAX,
      connectTimeoutMs: data.DB_CONNECT_TIMEOUT_MS,
      statementTimeoutMs: data.DB_STATEMENT_TIMEOUT_MS,
    }),
    corsAllowedOrigins: Object.freeze(origins),
    rateLimit: Object.freeze({
      windowMs: data.RATE_LIMIT_WINDOW_MS,
      maxRequests: data.RATE_LIMIT_MAX,
      authMaxRequests: data.RATE_LIMIT_AUTH_MAX,
    }),
    bodyLimitBytes: data.BODY_LIMIT_BYTES,
    auth: Object.freeze({
      jwtIssuer: data.JWT_ISSUER,
      jwtAudience: data.JWT_AUDIENCE,
      jwtAccessSecret: data.JWT_ACCESS_SECRET.length >= 32 ? data.JWT_ACCESS_SECRET : null,
      jwtAccessSecretConfigured: data.JWT_ACCESS_SECRET.length >= 32,
      jwtTtlSeconds: data.JWT_TTL_SECONDS,
      googleClientId: data.GOOGLE_CLIENT_ID.length > 0 ? data.GOOGLE_CLIENT_ID : null,
    }),
  });
}
