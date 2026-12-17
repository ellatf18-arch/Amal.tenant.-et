# AMAL API & Integration Status

**Verified against:** `feature/amal-staging-ci-security-audit` at `267f5fcd6a367ba53155e374c71808774aa64470`  
**Commercial MVP:** Digital Menu + QR for Jimma  
**Last source review:** 2026-12-17

This document supersedes the older Phase 4.1 stub inventory below. It distinguishes implemented backend routes from incomplete workflows and client-side demonstrations.

## 1. Implemented backend route surface

The Fastify router in `backend/src/http/routes/v1/index.ts` currently implements:

| Method | Route | Current behavior |
|---|---|---|
| GET | `/api/v1` | API/version and readiness metadata |
| GET | `/api/v1/public/m/:slug` | Published public menu DTO; no customer login |
| POST | `/api/v1/auth/register` | Email/password registration; can atomically create first unpublished business and OWNER membership |
| POST | `/api/v1/auth/login` | Email/password login |
| POST | `/api/v1/auth/google` | Google ID-token verification with signature/JWKS and claims checks |
| POST | `/api/v1/auth/password-reset/request` | Deliberately returns 503 until verified email delivery is configured; does not issue an undeliverable token |
| POST | `/api/v1/auth/password-reset/confirm` | Validates and consumes reset token, changes password, revokes existing sessions |
| POST | `/api/v1/auth/logout` | Authenticated session revocation |
| GET | `/api/v1/businesses/me/workspaces` | Lists only the caller's active business memberships |
| GET/PATCH | `/api/v1/businesses/me/profile` | Reads and updates selected tenant profile |
| GET/POST/PATCH/DELETE | `/api/v1/businesses/me/categories` and `/:categoryId` | Tenant-scoped menu category management |
| GET/POST/PATCH/DELETE | `/api/v1/businesses/me/products` and `/:productId` | Tenant-scoped menu product management |
| POST | `/api/v1/businesses/me/publish` | Publishes a menu after required visible category and available product checks |
| GET | `/api/v1/businesses/me/qr` | Creates/returns the selected business's primary QR record |
| GET | `/api/v1/businesses/me/qr.svg` | Generates downloadable SVG for the canonical public menu URL |

Protected tenant routes resolve the business from authenticated membership context; a client-supplied business ID is not accepted as proof of access. The owner web portal in `web-owner/` calls the API for registration/login, workspace selection, profile, categories, products, publishing and QR operations. The public menu in `web-menu/` adapts the API response and fails closed when a live menu cannot be loaded.

## 2. Implemented does not mean production released

The branch contains code for the route surface above, but end-to-end browser acceptance against a hosted API and a compatible Neon database has not been completed. The Android app remains primarily Room/local-repository driven; its Retrofit service is not yet the authoritative source for the business/menu workflows. Local demo screens must not be represented as server-backed platform roles or tenant security.

The latest successful GitHub Actions run is [49939917227](https://github.com/ellatf18-arch/Amal.tenant.-et/actions/runs/49939917227), on code commit `216bc11c3f9964d2245a6a9d3798facc9b44d82a`. It passed TypeScript checks, backend tests, menu/owner JavaScript syntax checks, migrations 001–011 on disposable PostgreSQL 16, security smoke tests, Node.js pool/RLS-context integration tests, Compose/Caddy validation and Docker builds. The five commits from that tested code commit to the current PR head are documentation-only; no application source files changed in that interval. The optional live-Neon step completed as a skip because `AMAL_NEON_RUNTIME_DATABASE_URL` is not configured.

## 3. Known incomplete backend workflows

These routes are registered but deliberately not implemented; they currently throw `NotImplementedError`:

- `POST /api/v1/businesses/me/subscriptions/bank-submissions` — manual AMAL subscription-payment submission persistence.
- `GET /api/v1/admin/tenants` — platform-admin tenant directory.
- `POST /api/v1/admin/payments/reviews/:submissionId` — manual subscription-payment review.

Also not implemented in the MVP:
- Product image upload/storage and media management (public menu only renders secure HTTPS media URLs when records already exist).
- Verified email delivery and password-reset email delivery.
- Google Sign-In in the owner web UI (backend verifier exists; provider/client configuration and UI integration remain).
- Subscription entitlement lifecycle and automatic/manual plan activation workflow.
- Orders, POS, inventory, customer checkout, AMAL-held payments, delivery, booking, messaging, AI automation and the wider business operating system.

AMAL does not collect or hold customer order payments. Customers pay the business directly using payment details the business chooses to publish.

## 4. Database and identity release blockers

Do not connect this backend to the existing `my-neon-project` branches (`amal-staging` or `production`) or run repository migrations there. Read-only inspection documented incompatible schema lineage: migration-ledger columns differ; Neon uses `sessions` and `business_memberships` while this backend expects `auth_sessions` and `memberships`; user/business/menu columns also differ. Existing Neon data must be preserved while a separate, disposable clean validation target is established.

The repository migration chain also requires an independent review before any shared database rollout, including confirmation that migration 007 is non-destructive in the current branch, runtime grants remain least-privilege, and every tenant-owned table and admin boundary is covered by real PostgreSQL tests. The passing CI run is useful disposable-PostgreSQL evidence, not proof of compatibility with either existing Neon branch.

## 5. Prioritized next engineering work

1. **Database baseline:** create/identify a clean disposable validation target; reconcile schema lineage and migration ledger; rehearse the exact migration chain without touching existing Neon data.
2. **Release security tests:** expand real PostgreSQL tests to two-tenant CRUD isolation across every tenant table, role boundaries, auth/session/reset-token operations, and pooled-connection context clearing.
3. **Web acceptance:** test registration, first-business creation, multiple-workspace switching, profile/category/product CRUD, publish/unpublish, QR SVG and public scanning on low-end Android/mobile networks.
4. **Owner onboarding completion:** configure verified email delivery, complete Google Sign-In UI, and implement product image upload/storage if pilot owners require it.
5. **Commercial readiness:** finish subscription submission/review, support/admin workflows, backups/restore, monitoring, alerting and operational runbooks before a real-business pilot.
6. **Android integration:** migrate business/menu workflows from Room-as-authority to the same backend API; retain Room for offline cache only, with explicit sync/conflict handling.

## 6. Release decision

**NO-GO for production or a real-business pilot at this point.** The branch is a substantial MVP implementation with passing disposable PostgreSQL CI, but live Neon validation, database-lineage reconciliation, hosted browser acceptance, email delivery, operational readiness and remaining commercial workflows are outstanding. No production database changes or deployment are authorized by this status document.
