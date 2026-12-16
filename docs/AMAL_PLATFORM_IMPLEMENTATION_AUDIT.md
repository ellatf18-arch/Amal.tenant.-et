# AMAL Platform — Implementation Reality & Integration Audit

**Audit date:** 2026-12-17  
**Repository:** `ellatf18-arch/Amal.tenant.-et`  
**Working branch:** `feature/amal-staging-ci-security-audit`  
**Commercial target:** Digital Menu + QR for Jimma, Ethiopia

This document distinguishes code that exists from features that are only local demonstrations, API contracts, or future work. It is not a production-readiness approval.

## 1. Executive assessment

AMAL has substantial Android UI and local-domain code, a lightweight public menu client, and a TypeScript/Fastify backend foundation. These pieces are not yet one integrated multi-tenant application.

The main integration gap is the source of truth: Android business, menu, membership, payment-review, support, and admin workflows currently operate through the local Room-backed repository. Firebase is used by a separate cloud repository for user profile/favorites/AI chat/translation data. A Retrofit API service exists, but the inspected application container only exposes it lazily; the inspected main ViewModel is built around the local repository and does not call the backend service. The backend itself implements only a subset of the API described in OpenAPI.

**Result:** the current Android application is a substantial local-first prototype, not yet a remotely synchronized commercial SaaS client. The public web menu has a usable static/demo shell and is being aligned with the backend DTO, but it still needs end-to-end browser testing against a compatible database and hosted API.

## 2. Frontend and client surfaces

### Android application

Existing source includes:
- Jetpack Compose screens for public site, customer experience, business workspace, employee workspace, organization workspace, platform admin, authentication, onboarding, settings, and AI/maps.
- Shared brand components, localization resources, theme typography/colors/motion, QR encoding/export utilities, and ViewModels.
- Room entities/DAO/database and DataStore preferences for local state.
- A local authorization guard and entitlement engine.

Important limitation:
- The inspected `AmalViewModel` initializes and observes the Room-backed `AmalRepository`; it seeds demo users/businesses when the local database is empty.
- `AppContainer` exposes a Retrofit `AmalApiService` configured for `https://api.amal.et/`, but the inspected app flow does not yet use it as the business/menu system of record.
- The Android UI must not be described as server-backed tenant security until each sensitive operation is enforced by the backend and PostgreSQL RLS.

### Public mobile-web menu

Existing source:
- `web-menu/index.html`
- `web-menu/styles.css`
- `web-menu/app.js`

The target URL is `https://amal.et/m/<business-slug>`; customers should scan with a normal camera and open the menu without installing an app or creating an account.

The public client previously assigned the raw API envelope directly to a view model expecting a different shape. The client now has an explicit adapter for the current backend response, refetches localized data when the language changes, handles unavailable live menus without silently showing a different business demo, and escapes dynamic storefront text before inserting it into HTML. Browser-level verification remains outstanding.

### Business-owner web dashboard and reusable web templates

The repository tree contains no complete web dashboard application package (for example, no React/Next/Vite workspace or web component library). The existing static `web-menu` is a customer-facing page, not the owner dashboard.

A production web workspace still needs to be designed and implemented with reusable templates for:
- Sign-in and account recovery
- Business onboarding and profile
- Menu categories and products
- Media uploads
- QR generation/download/print
- Subscription and manual bank-submission status
- Team access and audit history

Use the established AMAL visual system: Forest/Pine/Emerald/Mint/Gold, Plus Jakarta Sans, Noto Sans Ethiopic, responsive Bento-style dashboard, English/Amharic/Afaan Oromo, and reduced-data behavior.

## 3. Backend implementation status

The backend is a TypeScript/Fastify modular monolith using PostgreSQL, Zod validation, rate limiting, security headers, CORS, structured logging, and versioned routes.

Inspected implemented route surface includes:
- Health/readiness and API discovery
- Email/password registration and login
- Google ID-token verification
- Password-reset request/confirmation
- Logout/session revocation
- Public published storefront retrieval
- Business profile update through tenant transaction context

Inspected incomplete routes still throw `NotImplementedError`:
- Subscription bank-submission persistence
- Business QR retrieval
- Platform-admin tenant directory
- Manual payment review

The OpenAPI file describes additional categories/products/media/staff/organization/admin endpoints that are not all implemented in the inspected Fastify router. The API contract must be reconciled with actual implementation before a frontend treats those endpoints as available.

Security work in this branch includes strict JWT claim validation, Google JWKS signature verification and key-rotation retry, fail-closed session token-hash checks, duplicate migration-version detection, live database user/admin-claim matching, tenant transaction context for business profile writes, and atomic password-reset token consumption/password update/session revocation.

## 4. Database and persistence

### Current client-side persistence
- Room is used by the Android platform repository for business/menu/membership/payment/admin/support domain state.
- DataStore stores user preferences and related local settings.
- Firebase Firestore is a separate cloud data path for user profile, favorites, AI chat, and translation history.
- These stores are not yet a unified authoritative AMAL tenant database.

### Server-side PostgreSQL
- Repository migrations `001`–`009` define the intended server schema, RLS, roles/grants, and hardening.
- Migration `007` contains automatic orphan-row deletion/update operations. It must not be replayed against existing customer data without a reviewed backup, data-reconciliation plan, and explicit migration approval.
- Migration `009` revokes public execution of the consistency diagnostic function but does not itself grant a dedicated application admin role execution. Its admin predicate and execution model require a separate review.

### Connected Neon staging
The previously inspected Neon staging branch has a different schema lineage from the backend:
- Staging uses `sessions` and `business_memberships`; the backend currently queries `auth_sessions` and `memberships` (and role tables).
- Staging migration history lacks the version/checksum columns expected by the current migrator and contains duplicate version-010 migration names.
- Staging RLS and grants do not yet establish the intended least-privilege tenant boundary.

Do not point the current backend at that staging database or run the repository migrations against it until the schema lineage is reconciled. No Neon schema/data changes were made during this audit.

## 4A. Confirmed Neon schema error (read-only verification, 2026-12-17)

Connected project: `my-neon-project` (`calm-silence-00307864`), PostgreSQL 18, Free plan.
Both branches were inspected using read-only catalog queries:
- `amal-staging`: `br-broad-moon-awxhzov2`
- `production`: `br-plain-glade-awij5ll6`

The immediate migrator incompatibility is confirmed:
- Both branches have `public.schema_migrations(filename, checksum, applied_at)`.
- Current backend migrator expects `public.schema_migrations(version, filename, checksum_sha256, applied_at)`.
- The current migrator executes `SELECT version, filename, checksum_sha256 ...`, so the existing Neon table cannot satisfy that query.
- Both branches record two different applied migration files with numeric prefix `010`; the repository migrator currently rejects duplicate numeric migration versions.
- Production has applied `012_menu_analytics_events.sql`; staging has not. Their migration histories are not identical.

There is a deeper application-schema mismatch beyond the tracking table:
- Neon has `public.sessions(id_hash, user_id, expires_at, created_at)`, not the backend's expected `public.auth_sessions` with `token_hash`, `revoked_at`, and related fields.
- Neon has `public.business_memberships(business_id, user_id, role, created_at)`, not the backend's expected `public.memberships` and role foreign-key model.
- Neon `public.users` has `name`, `role`, and `status`, while the current backend expects fields including `full_name`, `is_platform_admin`, and `deleted_at`.
- Neon `public.businesses` and menu tables use a different column model from the repository's current initial schema.

Security catalog inspection also found RLS enabled but not forced on tenant tables; `users`, `sessions`, `password_reset_tokens`, `login_attempt_limits`, and migration history have no RLS. These conditions do not establish production-grade isolation.

**Conclusion:** This is not a Neon connectivity/password problem. The connected Neon database is from a different schema generation than the current backend. Merely adding missing migration-tracking columns would hide the first error but leave authentication, membership, and business-menu queries incompatible. Do not point the current backend at either branch yet.

**Safe remediation path:** keep the existing Neon project untouched as a preserved reference; establish a clean, versioned AMAL database baseline on a disposable/new database target; apply reviewed migrations and real PostgreSQL tests there; then cut the backend over only after schema compatibility, data-preservation, and security checks pass. Do not replay migration 007's destructive cleanup.

## 5. Recommended delivery sequence

### Gate A — establish one authoritative architecture
1. PostgreSQL/Neon is the authoritative platform database.
2. Backend APIs enforce authentication, RBAC, tenant membership, RLS, and audit logging.
3. Android Room becomes a cache/offline store, not an authorization authority.
4. Firebase remains limited to explicitly approved noncritical features or is retired from platform identity/data flows after a migration plan.
5. Define one stable API DTO contract shared by the web menu and Android client.

### Gate B — complete the revenue-first vertical slice
1. Business owner registration and business tenant creation in one safe transaction.
2. Business profile and unique public slug.
3. Category/product CRUD with server-side tenant checks and soft deletion.
4. Image upload flow with MIME/size limits and safe public URLs.
5. Publish/unpublish storefront.
6. Public `/m/<slug>` endpoint with only published public fields.
7. Canonical QR generation/export that resolves to the public mobile-web URL.
8. Manual AMAL subscription bank-submission workflow with idempotency and human review; no automatic activation from receipt screenshots.

### Gate C — production-quality templates and operations
1. Build the responsive business-owner web workspace and shared component system.
2. Connect Android to the same API and add offline cache/sync conflict handling.
3. Add role-specific employee and platform-admin flows only after backend RBAC endpoints exist.
4. Add real PostgreSQL integration tests for two-tenant isolation, RLS, grants, migrations, and admin boundaries.
5. Add frontend/browser tests, accessibility checks, Android build/tests, dependency/security scanning, and release checks.

### Gate D — controlled launch
- Verify backups/restore, migration rollback strategy, rate limits, monitoring, privacy-safe logs, and operational support.
- Complete Jimma pilot acceptance on real low-end Android devices and mobile networks.
- Do not deploy or change production infrastructure until the release gate is explicitly approved.

## 6. Current verification statement

- Backend CI typechecking and test-suite results are being tracked on the active pull request; do not treat local/mock tests as real PostgreSQL RLS proof.
- Public web-menu JavaScript syntax is being added to CI.
- No production deployment or Neon schema migration was performed.
- Phase 4.2 database security approval remains blocked on real PostgreSQL evidence and schema compatibility.
