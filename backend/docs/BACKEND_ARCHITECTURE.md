# AMAL 2027 — Backend Architecture, Security & Migration Guide (Phase 4.1)

## 1. Framework & Architectural Choice

- **Runtime & Stack:** **Node.js 22 + TypeScript (`strict: true`) + Fastify v5 + Zod v4 + `pg` (`node-postgres`)**.
- **Why Fastify + TypeScript + Zod + `pg`:**
  1. **Modular Monolith Boundaries:** Fastify plugin/route registration cleanly separates `health`, `public`, `auth`, `businesses`, `organizations`, and `admin` without premature microservice latency or deployment overhead.
  2. **Low-Latency Footprint for Ethiopian Mobile Networks:** Minimal serialization overhead and fast startup suitable for containerized or serverless cloud hosts.
  3. **Strict Compile-Time & Runtime Safety:** Zod validates both startup environment variables (`src/config/env.ts`) and every incoming HTTP parameter/query/body payload (`src/http/validation.ts`) before handlers execute.
  4. **PostgreSQL / Neon RLS Compatibility:** `node-postgres` (`pg.Pool`) supports TLS (`sslmode=require` / `verify-full`), parameterized queries, and transaction-scoped `SET LOCAL` / `set_config(..., true)` calls required for connection-pooled Row-Level Security.

## 2. Directory Structure

- `src/index.ts` — Process bootstrap, environment load, DB readiness check, and `SIGINT`/`SIGTERM` graceful shutdown.
- `src/app.ts` — Fastify instance builder wiring request IDs, redacted logging, CORS, security headers, rate limiting, error handling, health probes, and `/api/v1` routes.
- `src/config/env.ts` — Zod environment parser, origin validation, SSL policy checks, and `redactDatabaseUrl()` helper.
- `src/logging/logger.ts` — Structured JSON logger that redacts credentials, auth headers, tokens, and PostgreSQL connection URIs.
- `src/errors/appError.ts` — Typed `AppError` hierarchy and centralized error handler emitting sanitized `{ error: { code, message, requestId, details? } }`.
- `src/db/pool.ts` — `DatabasePool` abstraction, Neon-compatible SSL configuration, health probe, rollback-safe `withTransaction()`, and `withTenantTransaction()`.
- `src/db/migrator.ts` — Forward-only, transaction-wrapped SQL migration runner with `public.schema_migrations` version/checksum tracking.
- `src/security/` — `requestId.ts`, `headers.ts`, `cors.ts`, `rateLimiter.ts`, `audit.ts`, and fail-closed `authContext.ts` interfaces for Phase 4.2.
- `src/http/` — `validation.ts`, `routes/health.ts`, and `routes/v1/index.ts`.

## 3. Local Development Setup

1. Copy placeholders: `cp backend/.env.example backend/.env` (never commit `backend/.env`).
2. Install dependencies: `npm --prefix backend install`.
3. In local Phase 4.1 development without a database, `DB_REQUIRED=false` lets the server boot cleanly and report `database.status = "not_configured"` on `/health`.
4. To connect a local or Neon PostgreSQL database, set `DATABASE_URL` in `backend/.env` (kept outside git) and run `npm --prefix backend run db:migrate`.
5. Start dev watcher: `npm --prefix backend run dev`.

## 4. Environment Variable Reference (`backend/.env.example`)

| Variable | Default | Production Rule & Purpose |
| --- | --- | --- |
| `NODE_ENV` | `development` | `development \| test \| production` |
| `HOST` | `127.0.0.1` | Server bind host |
| `PORT` | `3000` | Server listen port (`0..65535`) |
| `LOG_LEVEL` | `info` | `fatal \| error \| warn \| info \| debug \| silent` |
| `TRUST_PROXY` | `false` | Enable only behind a trusted reverse proxy/load balancer |
| `DATABASE_URL` | `""` | **Required** (`postgres://` or `postgresql://`) when `DB_REQUIRED=true` or `NODE_ENV=production` |
| `DB_REQUIRED` | `false` | Forces `DATABASE_URL` presence and marks `/health/ready` `503` if DB unreachable |
| `DB_SSL_MODE` | `require` | `disable \| require \| verify-full` (`disable` prohibited in production or remote hosts) |
| `DB_POOL_MAX` | `10` | Max `pg.Pool` connections (`1..100`) |
| `DB_CONNECT_TIMEOUT_MS` | `5000` | Pool connect timeout in milliseconds |
| `DB_STATEMENT_TIMEOUT_MS` | `10000` | Per-session PostgreSQL `statement_timeout` |
| `CORS_ALLOWED_ORIGINS` | `https://amal.et,http://localhost:5173` | Explicit comma-separated origins; `*` wildcard is rejected and `http://` is rejected in production |
| `RATE_LIMIT_WINDOW_MS` | `60000` | Rate limit window in ms |
| `RATE_LIMIT_MAX` | `120` | General API max requests per window per IP |
| `RATE_LIMIT_AUTH_MAX` | `15` | Stricter `/api/v1/auth/*` max requests per window per IP |
| `BODY_LIMIT_BYTES` | `1048576` | Max HTTP request payload (1 MiB) |
| `JWT_ISSUER` | `https://api.amal.et` | Expected JWT `iss` claim |
| `JWT_AUDIENCE` | `amal-platform` | Expected JWT `aud` claim |
| `JWT_ACCESS_SECRET` | `""` | Signing key (`>= 32` chars; strictly required in production; fail-closed if missing) |
| `JWT_TTL_SECONDS` | `900` | Access token lifetime in seconds (`60..86400`) |
| `GOOGLE_CLIENT_ID` | `""` | Google OAuth2 Client ID (`aud` check for Google ID token verification; fail-closed if unconfigured) |

## 5. Database Migration Strategy

Existing migrations `001_initial_amal_schema.sql`, `002_rls_policies.sql`, and `003_seed_dev.sql` are preserved untouched.

- **Forward-Only Hardening (`004_migration_tracking_and_security_hardening.sql`):**
  - Creates `public.schema_migrations` (`version`, `filename`, `checksum_sha256`, `applied_at`).
  - Pins `SET search_path = pg_catalog, public` on all `SECURITY DEFINER` RLS helper functions (`amal_is_active_member`, `amal_has_active_support_grant`, `amal_is_platform_admin`).
  - Enables and forces RLS across the remaining private/tenant tables (`users`, `auth_sessions`, `password_reset_tokens`, `organizations`, `branches`, `departments`, `invitations`, `favorites`, `subscriptions`, `payment_reviews`, `employees`, `schedules`, `attendance`, `order_items`, `inventory_items`, `suppliers`, `purchase_orders`, `notifications`, `support_requests`, `audit_logs`) and adds missing policies for `qr_scan_events`, `memberships`, and `reservations`.
  - Replaces `FOR ALL` on `businesses`, `payment_submissions`, and `orders` with granular policies preventing hard deletes.
  - Revokes public defaults and grants least-privilege permissions to `amal_app_runtime` (`NOBYPASSRLS`).
- **Safe Runner (`src/db/migrator.ts`):**
  - Executes each pending migration inside an explicit `BEGIN` / `COMMIT` transaction (`ROLLBACK` on error).
  - Verifies SHA-256 checksums of already-applied migrations and fails immediately if modified (never runs destructive schema resets).
  - Skips `003_seed_dev.sql` by default and blocks `--include-dev-seed` whenever `NODE_ENV=production`.

## 6. Security Architecture & Remaining Blockers (Phase 4.3 Remediation)

- **JWT & Session Verification (`src/security/authVerifier.ts`):**
  - Strictly enforces `alg === "HS256"`, `typ === "JWT"`, configured `iss`/`aud`/`ttl`, non-empty `sub`/`sessionId`/`email`, boolean `isPlatformAdmin`, and `iat <= now < exp` relationships.
  - No fallback dev JWT secret exists; missing `JWT_ACCESS_SECRET` fails closed (`503` on auth operations, startup failure in `production`).
  - `PostgresAuthVerifier` requires a non-empty 64-character SHA-256 `token_hash` in `public.auth_sessions` matching the presented Bearer token via constant-time comparison, alongside active `revoked_at IS NULL` and `expires_at > now()`.
- **Google Identity Verification:** Uses `google-auth-library` (`OAuth2Client.verifyIdToken`) with cryptographic RSA signature verification against Google certificates, issuer/audience/expiry checks, `email_verified === true`, and key-rotation refresh. Fails closed (`503`) if `GOOGLE_CLIENT_ID` is unconfigured.
- **Transport & Header Hardening:** `nosniff`, `Referrer-Policy: no-referrer`, `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'`, `Permissions-Policy`, `Cross-Origin-Resource-Policy: same-site`, `Cache-Control: no-store` on auth/admin/tenant endpoints, and HSTS in production.
- **CORS Allowlist:** Echoes only exact configured origins; rejects unauthorized preflight `OPTIONS` with `403`.
- **Rate Limiting Limitation (OPEN BLOCKER):** `InMemoryRateLimitStore` is **process-local** and does not coordinate across multiple horizontally scaled backend instances. A shared distributed store (e.g., Redis) implementing `RateLimitStore` is required before multi-instance production scaling.
- **Password Reset Email Delivery (OPEN BLOCKER):** No transactional email provider (SMTP/Resend/SES) is provisioned. `POST /api/v1/auth/password-reset/request` fails closed with `503 SERVICE_UNAVAILABLE` without querying user records or leaking reset tokens until an `EmailDeliveryService` provider is configured.
- **Audit Logging & Request IDs:** Every request carries a validated or UUID `X-Request-Id`, and `FoundationAuditService` logs sanitized audit records without credentials or tokens.
