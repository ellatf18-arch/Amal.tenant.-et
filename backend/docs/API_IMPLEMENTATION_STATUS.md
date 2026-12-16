# AMAL 2027 — API Contract Audit & Implementation Status

**Specification Reviewed:** `/backend/api/openapi.v1.yaml` (OpenAPI `3.1.0`, base `/api/v1`)  
**Android Client Checked:** `/app/src/main/java/com/example/data/network/AmalApiService.kt`  
**Public Web Client Checked:** `/web-menu/app.js`

---

## 1. Backward Compatibility Guarantee

The 5 endpoints already declared in Android's `AmalApiService.kt` and the public endpoint used by `web-menu/app.js` are preserved at their exact `/api/v1/...` paths:

1. `GET /api/v1/public/m/{slug}?lang=EN|AM|OM`
2. `POST /api/v1/auth/login`
3. `POST /api/v1/auth/register`
4. `PATCH /api/v1/businesses/me/profile`
5. `POST /api/v1/businesses/me/subscriptions/bank-submissions` (requires `Idempotency-Key`)

In Phase 4.1, these routes validate request parameters, queries, headers, and strict JSON bodies via Zod, enforce fail-closed authentication hooks on protected paths, apply rate limiting, and return `501 NOT_IMPLEMENTED` (or `401` when unauthenticated) until PostgreSQL persistence and token verification are activated in Phase 4.2–5.

---

## 2. Route Implementation Status (Phase 4.3 Remediation)

| Method & Path | Status | Auth, Validation & Blockers |
| --- | --- | --- |
| `GET /health`, `GET /api/v1/health` | **Implemented** | Public health + redacted DB connectivity status |
| `GET /health/live` | **Implemented** | Public process liveness probe |
| `GET /health/ready` | **Implemented** | Returns `503` if required DB missing or configured DB unreachable |
| `GET /api/v1` | **Implemented** | Version & MVP readiness metadata |
| `GET /api/v1/public/m/:slug` | **Implemented (DB-backed)** | Validates `:slug` (`^[a-z0-9-]+$`) and `?lang=EN\|AM\|OM` |
| `POST /api/v1/auth/register` | **Implemented (DB-backed)** | Transactional scrypt hash + SHA-256 session hash + JWT; fail-closed if `JWT_ACCESS_SECRET` missing |
| `POST /api/v1/auth/login` | **Implemented (DB-backed)** | Constant-time scrypt verify + SHA-256 session hash + JWT; fail-closed if `JWT_ACCESS_SECRET` missing |
| `POST /api/v1/auth/google` | **Implemented (Cryptographic)** | `google-auth-library` RSA signature verification + `email_verified === true`; fails closed (`503`) if `GOOGLE_CLIENT_ID` unconfigured |
| `POST /api/v1/auth/password-reset/request` | **BLOCKED (Email delivery unconfigured)** | Fails closed (`503`) without probing users or leaking tokens until an `EmailDeliveryService` provider is provisioned |
| `POST /api/v1/auth/password-reset/confirm` | **Implemented (DB-backed)** | Atomic single-use claim (`used_at IS NULL`), password update, and full `auth_sessions` revocation |
| `POST /api/v1/auth/logout` | **Implemented (DB-backed)** | Fail-closed Bearer token + SHA-256 `token_hash` check + session revocation |
| `PATCH /api/v1/businesses/me/profile` | **Implemented (DB-backed)** | Fail-closed Bearer token + tenant role (`OWNER`/`MANAGER`/`ORG_ADMIN`) + strict Zod schema |
| `POST /api/v1/businesses/me/subscriptions/bank-submissions` | Contract stub (`401`/`422`/`501`) | Fail-closed Bearer token + `Idempotency-Key` + strict body |
| `GET /api/v1/businesses/me/qr` | Contract stub (`401`/`501`) | Fail-closed Bearer token |
| `GET /api/v1/admin/tenants` | Contract stub (`401`/`501`) | Fail-closed Bearer token |
| `POST /api/v1/admin/payments/reviews/:submissionId` | Contract stub (`401`/`422`/`501`) | Fail-closed Bearer token + UUID param check |

---

## 3. OpenAPI v1 Gaps Identified (No Breaking Changes Made)

Reviewing `backend/api/openapi.v1.yaml` against the Android app and `001`/`004` database schema identified these incomplete or missing specifications to add in Phase 4.2–5 without breaking existing routes:

1. **Missing Reusable Component Schemas:** `openapi.v1.yaml` defines `securitySchemes.bearerAuth` only and lacks `schemas` for `ErrorResponse`, `HealthResponse`, `PublicStorefrontDto`, `MenuCategoryDto`, `MenuItemDto`, `AuthSessionResponse`, and `PaymentSubmissionResponse`.
2. **Missing Health & Discovery Endpoints:** `/health`, `/health/ready`, and `GET /api/v1/public/businesses` (needed by Android Customer Discovery without login) are absent from `openapi.v1.yaml`.
3. **Missing Public QR Telemetry Endpoint:** `POST /api/v1/public/m/{slug}/scans` (or `?table=`/`?lang=` scan recording) is missing, while private `qrScans` stats must remain excluded from `PublicStorefrontDto`.
4. **Incomplete Auth Lifecycle:** `/auth/refresh`, `/auth/me`, `/auth/password-reset/confirm`, and staff invite acceptance (`/businesses/invitations/claim`) are not yet specified.
5. **Incomplete Business Owner & Staff Operations:** Missing `GET /businesses/me`, `GET /businesses/me/analytics`, `GET /businesses/me/staff`, `GET /businesses/me/subscriptions`, and `POST /businesses/me/qr/tables` (supporting table-scoped QR posters implemented in Android `AmalQrLinkUtil`).
6. **Incomplete Platform Admin Queues:** Missing `GET /admin/payments/reviews`, `GET /admin/support-requests`, `POST /admin/support-requests/{requestId}/revoke`, `GET /admin/audit-logs`, and `PATCH /admin/entitlements/{planCode}`.
7. **Android `AmalApiService.kt` Evolution Path:** Currently uses generic `Response<Map<String, Any?>>` return types. In Phase 4.2+, typed Moshi DTOs will be added alongside existing methods without breaking signatures until callers migrate.
