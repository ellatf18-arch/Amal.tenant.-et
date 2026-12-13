export const REDACTED_KEYS = new Set([
  'password',
  'passwordhash',
  'secret',
  'jwtsecret',
  'jwtaccesssecret',
  'token',
  'refreshtoken',
  'authorization',
  'cookie',
  'set-cookie',
  'database_url',
  'databaseurl',
  'connectionstring',
  'apikey',
]);

const POSTGRES_URI_REGEX = /\bpostgres(?:ql)?:\/\/[^\s"'`]+/gi;

export function sanitizeLogText(input: string): string {
  return input.replace(POSTGRES_URI_REGEX, (match) => {
    try {
      const u = new URL(match);
      if (u.username) u.username = '***';
      if (u.password) u.password = '***';
      return u.toString();
    } catch {
      return 'postgresql://<redacted>';
    }
  });
}

export function sanitizeLogValue(value: unknown, depth = 0): unknown {
  if (depth > 5) return '[MaxDepth]';
  if (value === null || value === undefined) return value;
  if (typeof value === 'string') return sanitizeLogText(value);
  if (typeof value === 'number' || typeof value === 'boolean') return value;
  if (value instanceof Error) {
    return {
      name: value.name,
      message: sanitizeLogText(value.message),
    };
  }
  if (Array.isArray(value)) {
    return value.map((item) => sanitizeLogValue(item, depth + 1));
  }
  if (typeof value === 'object') {
    const out: Record<string, unknown> = {};
    for (const [k, v] of Object.entries(value as Record<string, unknown>)) {
      if (REDACTED_KEYS.has(k.toLowerCase())) {
        out[k] = '[REDACTED]';
      } else {
        out[k] = sanitizeLogValue(v, depth + 1);
      }
    }
    return out;
  }
  return String(value);
}

export const FASTIFY_REDACT_PATHS: string[] = [
  'req.headers.authorization',
  'req.headers.cookie',
  'req.headers["x-api-key"]',
  'res.headers["set-cookie"]',
];

export type LogLevel = 'fatal' | 'error' | 'warn' | 'info' | 'debug' | 'silent';

export interface StructuredLogger {
  info(msg: string, meta?: Record<string, unknown>): void;
  warn(msg: string, meta?: Record<string, unknown>): void;
  error(msg: string, meta?: Record<string, unknown>): void;
}

const LEVEL_PRIORITY: Record<LogLevel, number> = {
  silent: 100,
  fatal: 60,
  error: 50,
  warn: 40,
  info: 30,
  debug: 20,
};

export function createStructuredLogger(level: LogLevel): StructuredLogger {
  const threshold = LEVEL_PRIORITY[level];
  const emit = (targetLevel: Exclude<LogLevel, 'silent'>, msg: string, meta?: Record<string, unknown>) => {
    if (LEVEL_PRIORITY[targetLevel] < threshold) return;
    const record = {
      timestamp: new Date().toISOString(),
      level: targetLevel,
      service: 'amal-backend',
      msg: sanitizeLogText(msg),
      ...(meta ? (sanitizeLogValue(meta) as Record<string, unknown>) : {}),
    };
    const line = JSON.stringify(record);
    if (targetLevel === 'error' || targetLevel === 'fatal') {
      console.error(line);
    } else if (targetLevel === 'warn') {
      console.warn(line);
    } else {
      console.log(line);
    }
  };

  return {
    info: (msg, meta) => emit('info', msg, meta),
    warn: (msg, meta) => emit('warn', msg, meta),
    error: (msg, meta) => emit('error', msg, meta),
  };
}
