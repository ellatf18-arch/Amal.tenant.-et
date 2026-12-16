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


## 10. Migration source-code review — additional blockers (2026-12-17)

A read-only review of the repository migrations 001–009 found additional reasons not to apply this migration chain to any existing database and not to approve Phase 4.2 yet.

### Migration 007 is not additive or non-destructive

Although its header describes it as additive, `007_amal_db_fk_precheck_and_runtime_role_hardening.sql` executes automatic `DELETE` statements against orphan products, product media, departments, and purchase orders, and `UPDATE` statements that set invalid employee/QR branch references to NULL. These changes can remove or alter business records. It must be rewritten as a report-only precheck plus explicit operator-reviewed remediation before it is eligible for any shared or production database. A clean empty database reduces the immediate data-loss risk but does not make this migration's behavior acceptable as a reusable release migration.

### Migration 008 contradicts its least-privilege claim

`008_amal_least_privilege_grants_and_precheck_report.sql` revokes the broad grants from migration 007, then grants SELECT/INSERT/UPDATE/DELETE on `users`, `auth_sessions`, and `password_reset_tokens` to `amal_app_runtime`. Those tables contain account credentials/session/reset-token security state and should not receive blanket runtime DML. The grant set needs to be split by operation and service boundary, with session issuance/revocation and password-reset consumption implemented through narrowly scoped server-controlled operations. The function and sequence privilege model also needs a complete inventory before approval.

### Migration 009 leaves its diagnostic function owner-only

`009_amal_final_security_hardening.sql` revokes execution of `amal_detect_inconsistent_records()` from PUBLIC and `amal_app_runtime`, then does not grant it to a dedicated admin/diagnostic role. Its internal platform-admin predicate does not itself grant SQL EXECUTE permission. Consequently, ordinary platform-admin application requests cannot call this function unless they connect as the function owner or another privileged role. Keep the function unavailable to the runtime role; if an admin diagnostic feature is required, expose a separately reviewed narrow execution path with a dedicated role and tests.

### Required remediation gate

1. Replace migration 007 cleanup with a non-mutating precheck/report; move any repair into a separately reviewed, explicit data migration with backup and row-count assertions.
2. Replace migration 008 broad account/security-table grants with operation-specific grants and tests proving the runtime role cannot directly alter credential, session, reset-token, migration-history, or audit data outside approved paths.
3. Define and test a deliberate diagnostic execution model for migration 009; do not grant broad function execution.
4. Run the complete 001–009 chain against disposable PostgreSQL 16+ from an empty database, then run real two-tenant RLS, role-boundary, auth/session, reset-token, and privilege tests as the actual runtime role.
5. Only after those gates pass should a clean Neon project be considered for migration. Existing Neon projects remain untouched.

**Current decision:** database migration remains NO-GO. These findings are source-code review findings; no SQL was executed and no Neon database was modified.


## 11. Migration remediation and PostgreSQL CI gate (2026-12-17)

This section supersedes the earlier proposed remediation wording in Section 10 where repository files have since been corrected on this feature branch.

### Changes now committed to the feature branch

- Migration 006 now performs a fail-closed, read-only precheck for cross-tenant/orphan references before adding composite foreign keys. It raises an exception with per-table counts; it does not delete or silently rewrite records.
- Employee branch deletion uses a column-scoped `ON DELETE SET NULL (branch_id)`, preserving the non-null tenant `business_id`. QR branch deletion retains the existing cascade behavior.
- Migration 007 no longer contains automatic DELETE/UPDATE cleanup or blanket grants/default privileges. It hardens the runtime group role and documents that caller-controlled `app.*` GUC values are not authentication.
- Migration 008 replaces blanket runtime grants with table/operation-specific privileges. User, session, and password-reset writes are column-scoped; runtime cannot update `users.is_platform_admin`, directly delete users, or directly delete sessions/reset tokens. Audit writes are insert-only; payment reviews are read-only to runtime.
- Migration 006 adds owner-scoped membership INSERT/UPDATE policies and explicit runtime EXECUTE grants for the helper functions used by those policies.
- Migration 008's inconsistency report covers products, media, departments, purchase orders, employees, and QR records. Its SECURITY DEFINER function remains unavailable to PUBLIC and the runtime role; no insecure admin execution grant was added.

### New automated database verification

- CI now provisions a disposable PostgreSQL 16 service.
- CI applies the complete repository migration chain 001–009 in order.
- CI runs `backend/db/tests/postgres_security_smoke.sql`, which checks runtime-role attributes, restricted account-column privileges, diagnostic function denial, forced RLS, cross-tenant business read isolation, cross-tenant update denial, and owner-authorized membership creation.
- GitHub Actions run `49909282085` for commit `9258d0e3fd0ea11f45328e770ee276613312d940` **passed**: PostgreSQL 16 initialized, all migrations 001–009 applied, and the real-PostgreSQL smoke test passed owner-before-membership bootstrap, cross-tenant business read isolation, cross-tenant business update denial, cross-tenant membership creation denial, and initial runtime privilege checks. Backend typecheck and unit suite also passed.
- The owner/role helper functions in that passing run are invoker-scoped; the owner predicate does not rely on a privileged SECURITY DEFINER bypass.
- GitHub Actions run `49909374333` for commit `290e13b43fc5249999bf168cb1c0b10763a2746d` **also passed** with the expanded test suite, including cross-tenant menu-category read isolation and cross-tenant menu-category update denial.
- The latest follow-up removes an unused runtime context diagnostic function from migration 007 and adds explicit assertions that runtime cannot delete sessions/reset tokens or update account deletion markers. Its CI run is queued/in progress; those last assertions still need confirmation.

### Remaining release blockers

1. Obtain a successful CI run applying all migrations 001–009 to PostgreSQL 16 and executing the smoke test. Fix every failure before proceeding.
2. Expand PostgreSQL tests to cover tenant writes across menu tables, support grants, platform-admin boundaries, password-reset single-use, and connection-pool context isolation.
3. Review the `public_storefronts` view security model and the trust boundary for caller-settable `app.*` GUC values.
4. Decide whether migration 009's diagnostic function needs an application-facing admin route. It remains owner-only until a safe, independently authenticated execution path is designed.
5. Reconcile the existing Neon schema mismatch separately. Do not connect or migrate either existing Neon branch.

**Current decision:** migration work is being corrected on the feature branch; Neon remains untouched, Phase 4.2 remains NO-GO, and no merge or deployment is authorized.


## 12. Clean Neon PostgreSQL 18 validation (2026-12-17)

A separate Free-plan Neon project was created specifically for validation, leaving the previously connected `my-neon-project` and both of its existing branches untouched.

- Validation project: `amal-clean-validation` (`flat-wave-45431158`)
- PostgreSQL: 18.7, region `aws-us-east-1`
- Compute: 0.25 CU min/max, scale-to-zero timeout set to zero
- Default branch `amal-validation` remains empty and unchanged.
- Non-default branch `migration-validation-2` (`br-calm-dust-am6dcfog`) was used for schema validation.
- A first validation attempt showed that Neon does not allow the project owner to ALTER ROLE attributes that require SUPERUSER. Migration 007 was changed to validate that the runtime role already exists and is non-login/non-superuser/non-createdb/non-createrole/non-replication/non-BYPASSRLS, without attempting privileged role changes.
- The complete current migration chain 001–009 then applied successfully to the PostgreSQL 18 validation branch.
- A temporary login probe role was created only on that non-default validation branch, granted membership in `amal_app_runtime`, and used to exercise the runtime privilege/RLS paths because Neon’s SQL proxy rejects `SET ROLE` even when membership exists.
- The live PostgreSQL 18 smoke test passed: owner bootstrap before membership, tenant A business/menu isolation from tenant B, cross-tenant writes returning zero rows, tenant A membership creation for its own business, and denial of membership creation in tenant B. The runtime role was verified as `NOBYPASSRLS`.
- GitHub Actions also passed against PostgreSQL 16 after the managed-role migration correction (run `49910475923` for commit `01ecb7fe07dd74f90f2d8338a0c9b01a00a9d0d9`): typecheck, unit tests, migration application 001–009, and PostgreSQL smoke test all succeeded.

### Remaining gates

1. Extend the PostgreSQL tests for support-grant approvals, platform-admin actions, auth session issuance/revocation, password-reset single-use, and pool-context isolation.
2. Review the public storefront view's exact exposed fields and the caller-controlled custom GUC trust boundary before Phase 4.2 approval.
3. Reconcile the existing Neon schema lineage only through a separately reviewed migration/backup/cutover plan. Do not replay this chain against the existing project.
4. Keep the PR draft until all tests and schema reviews are complete. No merge, production migration, or deployment has occurred.

**Current decision:** clean validation migrations are now passing on PostgreSQL 16 CI and PostgreSQL 18 Neon. Phase 4.2 is improved but remains NO-GO pending the remaining security tests and public-view/authentication trust-boundary review.


## 13. Application RLS context and public-menu integration (2026-12-17)

The next application-layer review found that database migrations passing was not sufficient: the backend queried RLS-protected `users` and `memberships` before setting transaction-local identity, and it did not reject a privileged database login. The following corrections are now on this feature branch.

### Runtime connection and transaction boundary

- `checkHealth()` now verifies both `current_user` and `session_user` are non-superuser, non-BYPASSRLS, non-CREATEDB, non-CREATEROLE, and non-replication roles. Unsafe owner connections fail readiness.
- `withRlsIdentityTransaction()` checks role attributes and sets `app.current_user_id` / `app.current_business_id` transaction-locally before any RLS-protected user or membership lookup.
- Added `withUserTransaction()` for verified existing users and `withNewUserTransaction()` for server-generated new-user UUIDs.
- `withTenantTransaction()` now performs the database-backed admin and membership checks after RLS identity is established.
- Auth session verification, tenant membership resolution, logout, password-reset operations, and authenticated audit persistence now use user-scoped RLS transactions rather than unscoped direct queries.
- `scripts/migrate.ts` now requires `MIGRATION_DATABASE_URL`; schema migrations must not run using the application runtime `DATABASE_URL`. The application URL must use a dedicated non-privileged login role that inherits `amal_app_runtime`.

### Public digital menu boundary

- Public business details are served through the explicit `public_storefronts` projection view, which contains only storefront fields and direct business payment details intended for customers.
- The base `businesses` table remains tenant-scoped; no public SELECT policy is left on the base table.
- Published, visible categories, available products, and primary product media have public SELECT policies that resolve publication through the storefront projection. Tenant write policies remain membership-scoped.
- The public API now queries the projection view instead of `SELECT b.*` from the base business table.
- Added narrowly scoped SECURITY DEFINER exact-match lookup functions for login and password-reset discovery, plus a self-registration insert policy that requires the inserted user ID to match the server-generated transaction identity. Runtime cannot set the platform-admin flag.

### Latest validation

- GitHub Actions run `49912949383` for commit `83d4e9ad` **passed**: Node typecheck, test suite, full migrations 001–009 on disposable PostgreSQL 16, and the expanded smoke test.
- Clean Neon PostgreSQL 18 branch `migration-validation-3` applied the updated migration 009 and passed the same smoke checks through a temporary non-privileged login probe inheriting `amal_app_runtime`: public storefront projection, no public base-business visibility, public catalog reads, auth lookup functions, self-registration, owner membership bootstrap, cross-tenant business isolation, and tenant-scoped writes.
- The temporary validation branch is non-default. The validation project's default branch and the pre-existing Neon project remain unchanged.

### Remaining release blockers

1. Add real PostgreSQL integration tests for the Node `withUserTransaction` / `withTenantTransaction` code paths using the actual runtime login role (not only SQL smoke equivalents).
2. Add support-grant approval/expiry, platform-admin actions, password-reset single-use/session revocation, and pooled-connection GUC isolation tests.
3. Review auth lookup function ownership, execution grants, rate limiting, and reset-token delivery. The current password-reset route persists a token but delivery integration remains incomplete.
4. Confirm the deployment secret path provides a dedicated runtime login URL and a separate migration URL; never use `neondb_owner` for app traffic.
5. Keep PR #1 draft and do not merge/deploy until these gates pass.

**Current decision:** database migrations and SQL-level tenant/public-menu tests pass on PostgreSQL 16 and PostgreSQL 18. The backend RLS transaction boundary has been corrected in source, but full app-to-PostgreSQL integration and remaining auth/support/admin tests are still required. Phase 4.2 remains NO-GO.


## 14. Pool-wide role enforcement and audit/auth session controls (2026-12-17)

Further hardening now applies the runtime-role boundary to every application database query, not only user/tenant transactions.

- `PostgresDatabasePool.query()` now acquires one connection, validates both effective and login-role attributes, and only then executes application SQL. This covers public menu queries and narrow authentication lookup functions as well as other direct query paths.
- `withTransaction()` applies the same check before beginning runtime transactions. A privileged owner/BYPASSRLS connection is refused before any application statement runs.
- The migration CLI explicitly uses connection mode `migration` and requires `MIGRATION_DATABASE_URL`; the running API uses only the non-privileged `DATABASE_URL`.
- Audit-log INSERT RLS now requires the actor UUID and email to match the transaction identity/database user, and requires any non-null business ID to be a tenant the actor can access or an approved support/admin context.
- The PostgreSQL smoke test now covers own-session creation/revocation, denial of cross-tenant session revocation, password-reset token creation/consumption/single-use lookup, own password-hash update, audit actor/email binding, and denial of cross-tenant audit writes.
- GitHub Actions run `49914353707` for commit `5d1dd1fe` **passed**: typecheck, backend unit suite, all migrations 001–009 on PostgreSQL 16, and the expanded database smoke test.
- On Neon PostgreSQL 18 validation branch `migration-validation-3`, the temporary login probe's direct SELECT grants were revoked. It has zero direct table grants and inherits runtime permissions only from `amal_app_runtime`; it remains `NOBYPASSRLS`, non-superuser, non-CREATEDB, non-CREATEROLE, and non-replication. Public storefront/catalog and auth lookup queries continued to work through runtime grants. Live checks also passed for tenant-scoped session operations and audit actor/tenant boundaries.

**Remaining release gates:** full Node backend-to-Neon integration using a production-equivalent runtime login role; support-grant and platform-admin workflows; connection-pool context-isolation tests; and password-reset delivery integration. Phase 4.2 remains NO-GO until those pass. No merge or deployment has occurred.


## 15. Real Node.js-to-Neon runtime integration gate (2026-12-17)

Added an opt-in integration test at `backend/test/neon-runtime.integration.test.ts` and a GitHub Actions step.

The integration test uses the actual `pg` driver and `PostgresDatabasePool` against the configured Neon runtime login. It verifies:

1. The live backend connection passes the pool's database-role health check.
2. Two simultaneous transactions on a two-connection pool keep distinct transaction-local user identities.
3. The business context remains empty when not requested.
4. Transaction-local user/business GUCs are cleared before a pooled connection is reused.
5. The active database role is the same as the login role and passes the privileged-role checks.

The workflow runs this test only when the repository Actions secret `AMAL_NEON_RUNTIME_DATABASE_URL` is configured. It does not need or accept a migration-owner connection string. Configure that secret with a dedicated login role that inherits `amal_app_runtime`, has no direct grants, and has no superuser, BYPASSRLS, CREATEDB, CREATEROLE, or REPLICATION attributes. Do not use the Neon owner or a migration URL.

Without that secret, the workflow clearly reports the live integration step as skipped; local PostgreSQL migrations and smoke tests still run. This is an explicit remaining gate, not a claimed pass.

The runtime guard was also tightened: it rejects a session that has membership in any elevated PostgreSQL role (including indirect membership) and rejects a connection where `current_user` differs from `session_user`. Unit tests cover both conditions.

**Release status:** the actual Node-to-Neon test is implemented but not yet executed against Neon because no secure runtime connection secret is configured in GitHub Actions. Phase 4.2 remains NO-GO until that live test and the remaining support/admin, full request-path, and reset-delivery tests pass.


## 16. Elevated-role inheritance and column-level runtime grant verification (2026-12-17)

The runtime role guard now rejects both direct privilege flags and membership (including indirect membership) in any elevated PostgreSQL role with SUPERUSER, BYPASSRLS, CREATEDB, CREATEROLE, or REPLICATION. It also requires `current_user = session_user`, preventing role-switched connections. The exact membership query was executed against Neon PostgreSQL 18: the owner correctly reports elevated membership; the dedicated runtime probe reports none.

A follow-up grant audit initially appeared to show missing account-table DML because PostgreSQL's `has_table_privilege(..., 'INSERT'/'UPDATE')` reports table-level grants and does not include the intended column-level grants. This was a false alarm, not a missing permission. The correct `has_column_privilege` checks against the inherited runtime role all passed for the actual backend operations:

- User registration INSERT fields and password-hash / updated-at UPDATE.
- Authentication-session INSERT fields and revoked-at UPDATE.
- Password-reset-token INSERT fields and used-at UPDATE.

The role continues to have no table-wide INSERT/UPDATE/DELETE grant on those account tables, and no direct table grants on the temporary login probe. This preserves operation-scoped least privilege.

Latest GitHub Actions run `49915459302` for commit `c30047c4` passed: JavaScript syntax check, TypeScript typecheck, backend tests, PostgreSQL 16 migrations 001–009, and the PostgreSQL tenant-isolation/security smoke test. The optional real Node-to-Neon integration step is present; it only executes when the repository secret `AMAL_NEON_RUNTIME_DATABASE_URL` is configured. Its execution against Neon is still a release gate, not a claimed pass.


## 17. Authentication column-grant tightening (migration 010)

A source-to-grant comparison found two unnecessary runtime update permissions:

- `users.email_verified_at` was updatable by the runtime role even though no current API route updates it. This could let an application path mark an existing account as verified without the provider's verification flow.
- `auth_sessions.token_hash`, `refresh_token_hash`, and `expires_at` were updatable although the current API only needs to revoke sessions. Unnecessary access could permit credential replacement or session lifetime extension.

Added additive migration `010_tighten_auth_column_update_grants.sql` to revoke those update privileges while retaining:
- `users.password_hash` / `updated_at` updates for password reset;
- `auth_sessions.revoked_at` updates for logout and password-reset revocation;
- `password_reset_tokens.used_at` updates for single-use token consumption;
- the required insert-column grants for registration, Google sign-in and session/token issuance.

The PostgreSQL smoke test now asserts both the denied and retained column privileges. The migration ledger unit test includes migration 010. CI is running against this change; Neon validation-branch application and privilege re-check remain pending.


### Migration 010 validation update

The two privilege-revocation statements from migration 010 were applied to the non-default Neon validation branch `migration-validation-3`. Live `has_column_privilege` checks using the inherited runtime login confirmed:
- UPDATE denied for `users.email_verified_at`;
- UPDATE denied for session token hashes and session expiry;
- UPDATE retained for `auth_sessions.revoked_at`, `users.password_hash`, and `password_reset_tokens.used_at`.

This direct validation-branch DDL check did not insert a migration-ledger row. The application migrator will safely execute the idempotent REVOKE statements again and record migration 010 when the backend is connected using the separate migration credential.


## 18. Revenue-first menu onboarding and QR delivery implementation

Implemented on the feature branch:

- Registration can optionally create the first business in the same database transaction as the user and session. The new business starts unpublished and receives an ACTIVE OWNER membership. The category must exist and support menu catalog operations.
- Registration input conditionally requires business name, category code, business address and phone when `createNewBusiness=true`.
- Added tenant-scoped category CRUD and product CRUD. The business ID is taken only from verified membership context; no client-supplied tenant ID is accepted.
- Product creation and category reassignment verify that the category belongs to the same business. Products/categories are soft-deleted rather than physically deleted.
- Menu publishing is owner-only and requires at least one visible category and one available product.
- QR records use the canonical `https://amal.et/m/<slug>` public URL. Added `GET /businesses/me/qr.svg` to generate a standalone SVG QR code.
- Vendored `qrcode-generator` 2.0.4 under its MIT license; the source and license are included under `backend/src/vendor/` and tested by `backend/test/qr-generator.test.ts`.
- Expanded PostgreSQL smoke coverage for runtime self-registration, business creation, initial OWNER membership, category/product creation, publishing, canonical QR record insertion, dual-controlled support approval, read-only support scope and expired-grant denial.

The business onboarding and menu API code has typechecked in an earlier CI run; the latest expanded integration workflow is still running. No production database, merge or deployment has been touched.


## 19. Lightweight owner portal

Added `web-owner/`, a framework-free mobile-responsive business workspace that consumes the new API endpoints:

- Owner registration and sign-in; registration creates the first business.
- Category creation/removal with EN/AM/OM names.
- Product creation, editing, availability and soft deletion with ETB pricing.
- Menu publishing and QR SVG retrieval/download.
- Access token stored only in browser `sessionStorage`, not persistent local storage.
- Dynamic labels and product data are written with DOM `textContent`, not interpolated into HTML.
- Added a CI JavaScript syntax check for the owner portal.

The customer storefront now defaults to `https://api.amal.et` while still allowing a staging override. Both static apps need hosting rewrites: `/m/:slug` to `web-menu/index.html` and `/owner/` to `web-owner/index.html`.

**Remaining product gates:** product image upload, direct-payment profile editing, password-reset email delivery, public hosting rewrites/DNS, and end-to-end live browser testing after API deployment.


## 20. Primary QR record concurrency protection (migration 011)

The QR retrieval endpoint previously used a read-then-insert sequence. Two simultaneous first-time requests could create duplicate primary QR records for one business.

Added migration `011_one_primary_qr_record_per_business.sql`:
- Fails closed if duplicate main QR records already exist.
- Adds a partial unique index on `qr_records(business_id)` where `branch_id IS NULL`.
- Does not delete or merge existing records.

The API now uses `INSERT ... ON CONFLICT ... DO NOTHING` and re-reads the winning row after a concurrent insert. The PostgreSQL smoke test asserts that a second primary QR record is rejected.

The Neon validation branch had no pre-existing duplicates; the unique index was applied and verified there. The default branch and old production project remain unchanged.


### Full CI result for migrations 001–011 and owner portal

GitHub Actions run `49919661030` for commit `b5f3cf39` **passed**:
- Public menu JavaScript syntax check.
- Owner portal JavaScript syntax check.
- Backend TypeScript typecheck.
- Backend unit/integration test suite.
- Migrations 001–011 applied to disposable PostgreSQL 16.
- Expanded PostgreSQL RLS, tenant-isolation, support dual-control, business onboarding, menu publishing and QR uniqueness smoke tests.

The optional Node.js-to-Neon integration step did not run because `AMAL_NEON_RUNTIME_DATABASE_URL` is not configured as a GitHub Actions secret. The Neon PostgreSQL 18 validation branch has had the 010/011 DDL checks applied directly; those DDL checks were not entered into its migration ledger, so the migrator will safely replay the idempotent statements and record their checksums when the migration connection is configured.

Password-reset request now returns HTTP 503 until an email delivery provider is configured. It no longer stores a token that cannot be delivered or falsely claims an email was sent.
