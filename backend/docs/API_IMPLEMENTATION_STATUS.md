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

## 2. Phase 4.1 Route Implementation Status

| Method & Path | Status (Phase 4.1) | Auth & Validation |
| --- | --- | --- |
| `GET /health`, `GET /api/v1/health` | **Implemented** | Public health + redacted DB connectivity status |
| `GET /health/live` | **Implemented** | Public process liveness probe |
| `GET /health/ready` | **Implemented** | Returns `503` if required DB missing or configured DB unreachable |
| `GET /api/v1` | **Implemented** | Version & MVP readiness metadata |
| `GET /api/v1/public/m/:slug` | Contract stub (`501`) | Validates `:slug` (`^[a-z0-9-]+$`) and `?lang=`/`?low_data=` |
| `POST /api/v1/auth/register` | Contract stub (`501`) | Strict Zod body, auth rate limit, audit log |
| `POST /api/v1/auth/login` | Contract stub (`501`) | Strict Zod body, auth rate limit, audit log |
| `POST /api/v1/auth/password-reset/request` | Contract stub (`501`) | Strict Zod body, auth rate limit |
| `POST /api/v1/auth/logout` | Contract stub (`401`/`501`) | Fail-closed Bearer token check |
| `PATCH /api/v1/businesses/me/profile` | Contract stub (`401`/`501`) | Fail-closed Bearer token + strict profile schema |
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
