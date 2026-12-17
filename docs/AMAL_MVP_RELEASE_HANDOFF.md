# AMAL Digital Menu + QR MVP — Release Handoff

## Project and release scope

AMAL remains the existing multi-tenant project in this repository. The first commercial release is the revenue-first Digital Menu + QR experience for Jimma businesses. The customer scans a QR code and opens `https://amal.et/m/<slug>` in a mobile browser without installing an app or creating an account.

The wider AMAL vision remains a modular business platform. Orders, POS, inventory, social/communications, delivery, subscriptions, AI and automation are later phases; they must not be represented as working MVP features until implemented and tested.

## Current implementation status

The current feature branch contains:

- Email/password registration and login, optional atomic first-business creation, and OWNER membership.
- Tenant-scoped category/product CRUD and owner-authorized publishing.
- Authenticated workspace discovery for the current user.
- Explicit business workspace selection for users with multiple active memberships; the server verifies ACTIVE membership on every tenant-scoped request and never chooses an arbitrary first membership.
- Owner portal workspace switcher and tenant-scoped business profile read/update.
- Business profile fields for name, multilingual taglines, address, phone, opening hours, open/closed status, WhatsApp/Telegram, and direct Telebirr/CBE customer-payment details.
- Canonical public menu URL, race-safe primary QR record, generated SVG QR download, clickable public-menu preview link, and stale QR preview clearing when switching businesses.
- Public customer menu with EN/AM/OM labels, localized opening hours, and lazy-loaded HTTPS product images when media records already exist. Low-data mode suppresses product images.
- Public menu data is fail-closed if the API is unavailable; no private business analytics are exposed in the customer menu.
- PostgreSQL migrations 001–011, RLS/security smoke tests, deployment Dockerfiles, Caddy configuration, Compose model and runbook.
- Repaired OpenAPI 3.1 specification for the implemented MVP routes.

**Not implemented yet:** product image upload/storage; Google Sign-In UI; verified email delivery and password-reset delivery; subscriptions and manual subscription-payment review; customer ordering/payment processing; hosting, DNS and production deployment.

AMAL does not collect or hold customer order payments. The public menu may show the business's own Telebirr/CBE payment details so customers pay the business directly.

## Latest verified CI result

GitHub Actions run [49939917227](https://github.com/ellatf18-arch/Amal.tenant.-et/actions/runs/49939917227) completed successfully for commit `216bc11c3f9964d2245a6a9d3798facc9b44d82a`.

The workflow passed:

- Public menu and owner portal JavaScript syntax checks.
- Backend TypeScript typecheck and automated tests.
- PostgreSQL 16 migrations 001–011 on a disposable CI database.
- PostgreSQL tenant-isolation and least-privilege smoke tests.
- Node.js runtime connection and transaction-local RLS context integration tests against disposable PostgreSQL 16.
- Compose configuration validation, Caddyfile validation, and production backend/web Docker image builds.

### Real runtime integration coverage

The CI workflow now creates a temporary `amal_ci_runtime` login in its disposable PostgreSQL service. It inherits the non-login `amal_app_runtime` role and has no superuser, BYPASSRLS, CREATEDB, CREATEROLE or replication privileges.

The dedicated integration step ran both `pg-integration.test.js` and `neon-runtime.integration.test.js` against that local PostgreSQL service. Both passed with zero skips. It verifies the actual Node.js `pg` pool, runtime-role safety, concurrent transaction-local user identity isolation, and clearing of RLS context when pooled connections are reused.

This is real Node.js/PostgreSQL integration evidence, but it is **not** evidence of connectivity to the actual Neon project.

## Remaining GitHub Actions secret for live Neon validation

The optional live Node-to-Neon test remains skipped until this repository secret is configured:

- Name: `AMAL_NEON_RUNTIME_DATABASE_URL`
- Purpose: opt-in live Node.js `pg` pool and transaction-local RLS integration test.
- Target: the separate Neon validation project/branch, not production.
- Login role: use a dedicated non-privileged login inheriting `amal_app_runtime`; never use `neondb_owner` or a privileged migration owner.

A fresh read-only Neon metadata check confirms project `flat-wave-45431158` has branch `migration-validation-3` (`br-frosty-rice-am1unmtu`), with `amal_app_runtime` configured as `no_login` and `amal_ci_runtime_probe` configured for password authentication. No connection string or password was retrieved. Use this dedicated login for the live test only after the GitHub Actions secret is explicitly configured.

Add the secret in GitHub → repository Settings → Secrets and variables → Actions → New repository secret. Obtain the connection string from Neon for the dedicated runtime login. Do not paste credentials into chat, source files, commits or pull-request comments.

The disposable PostgreSQL CI tests no longer require an `AMAL_TEST_DATABASE_URL` repository secret; the workflow supplies its own ephemeral local test URL.

## Production backend environment

When production hosting is selected, configure these server-side variables in the hosting provider's secret manager:

| Variable | Required value |
|---|---|
| `NODE_ENV` | `production` |
| `DB_REQUIRED` | `true` |
| `DB_SSL_MODE` | `require` |
| `DATABASE_URL` | Production database URL for a dedicated non-privileged login inheriting `amal_app_runtime` |
| `MIGRATION_DATABASE_URL` | Separate privileged migration-only URL; never expose to the API runtime |
| `JWT_ACCESS_SECRET` | Random secret, at least 32 characters |
| `JWT_ISSUER` | `https://api.amal.et` |
| `JWT_AUDIENCE` | `amal-platform` |
| `CORS_ALLOWED_ORIGINS` | `https://amal.et` (add `https://www.amal.et` only if that origin is used) |
| `GOOGLE_CLIENT_ID` | Required only when Google Sign-In is configured |

The application runtime must never connect as the migration owner. The migration CLI requires `MIGRATION_DATABASE_URL` and uses migration-only connection mode.

## Hosting and domain configuration

- API origin: `https://api.amal.et`.
- Customer menu app: serve `web-menu/`.
- Owner portal: serve `web-owner/` at `/owner/`.
- Rewrite `/m/:slug` to `/web-menu/index.html` while preserving the path.
- Rewrite `/owner` to `/web-owner/index.html`.
- Configure HTTPS and CORS for the actual deployed origin.
- Public menu access requires no customer login or app installation.

No hosting provider has been selected or connected for this repository. DNS records, TLS and production rewrites have not been applied.

## Remaining release gates

1. Run the Node.js runtime/context-isolation test against the actual Neon validation branch using the dedicated non-privileged runtime login.
2. Select and configure a verified email delivery provider. Password-reset requests currently return HTTP 503 and do not create an undeliverable reset token.
3. Complete Google Sign-In in the owner UI after the client ID/provider configuration is supplied; the backend verification route exists.
4. Implement secure product image upload/storage if the pilot requires owners to upload images. Current public-menu image rendering only consumes existing HTTPS media URLs.
5. Configure hosting, DNS, TLS and rewrites, then perform browser end-to-end acceptance tests for registration, workspace switching, profile editing, menu CRUD, publishing, QR download and public scanning.
6. Complete backup/restore rehearsal, monitoring, alerting, rate-limit review and operational runbooks before a real-business pilot.
7. Review the old Neon schema mismatch and prepare a separate cutover plan. Do not run migrations against the old schema blindly.

## Validation branch observation

A prior read-only check of `amal-clean-validation / migration-validation-3` confirmed the runtime login role and the one-primary-QR partial unique index. Its `public.schema_migrations` table had no rows at that time. Therefore, that branch was not evidence that the Node migration runner had recorded migrations 001–011 there. Do not run the migration runner against that existing schema blindly; use a fresh empty validation branch for a complete migration-runner rehearsal.

## Dependency pin audit

The independent GitHub Actions pin checker reviewed the current `.github/workflows/backend-ci.yml` and classified both direct action references as full commit SHAs:

- `actions/checkout@11bd71901bbe5b1630ceea73d27597364c9af683`
- `actions/setup-node@49933ea5288caeca8642d1e84afbd3f7d6820020`

Result: 2 full-SHA references, 0 unresolved references. This is a direct-reference format check; it does not verify commit provenance, expand transitive dependencies or inspect workflow dependency lockfiles.

## Live preview status

Ronda previously could not create a preview for this repository: its detector classified the repository root as an Android project and refused to retry with an app-folder override. The Ronda workspace could see a separate existing project, `abdmesu-maker/amal-platform`, but that is not this feature branch and must not be treated as a preview of the current code.

No separate repository was created for previewing.

## Safety and release status

- Pull request #1 is open, draft and unmerged.
- Current branch: `feature/amal-staging-ci-security-audit`.
- Latest verified commit: `216bc11c3f9964d2245a6a9d3798facc9b44d82a`.
- No production database migration, paid infrastructure provisioning, DNS change or deployment has been performed.
- The separate Neon validation branch is not being modified by this work.
- Release status remains **NO-GO** until live Neon verification, provider configuration, deployed-domain E2E tests and operational checks have evidence.
