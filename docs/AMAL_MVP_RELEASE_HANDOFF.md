# AMAL Digital Menu + QR MVP — Release Handoff

## Current implementation status

The feature branch contains:
- User registration with optional atomic first-business creation and OWNER membership.
- Tenant-scoped category/product CRUD.
- Owner-only menu publishing.
- Canonical public menu URL: `https://amal.et/m/<slug>`.
- Race-safe primary QR record and generated SVG QR download.
- Lightweight owner portal in `web-owner/`.
- Public customer menu in `web-menu/`.
- PostgreSQL migrations 001–011 and expanded RLS/security smoke tests.

GitHub Actions run `49921658936` (run #283, commit `520df5ef63422baac21634bb29f2eb686d97ec4d`) passed the JavaScript checks, backend typecheck/tests, migrations 001–011 on disposable PostgreSQL 16, and PostgreSQL tenant/security smoke tests. The separate Neon runtime test and real PostgreSQL integration test were skipped because their repository secrets were not configured.

## Required GitHub Actions secret

The optional live Node-to-Neon test is skipped until this repository secret exists:

- Name: `AMAL_NEON_RUNTIME_DATABASE_URL`
- Purpose: opt-in live Node.js `pg` pool integration test.
- Target: separate Neon validation project, branch `migration-validation-3`, database `neondb`.
- Login role: `amal_ci_runtime_probe` on the validation branch; it is a dedicated login inheriting `amal_app_runtime` and has no superuser, BYPASSRLS, CREATEDB, CREATEROLE or replication attributes. Never use `neondb_owner`.

Add it in GitHub → repository Settings → Secrets and variables → Actions → New repository secret. Obtain the connection string from Neon for the dedicated runtime login. Do not paste credentials into chat, source files, commits or pull-request comments.

## Production backend environment

When production hosting is selected, configure these server-side variables in the hosting provider's secret manager:

| Variable | Required value |
|---|---|
| `NODE_ENV` | `production` |
| `DB_REQUIRED` | `true` |
| `DB_SSL_MODE` | `require` |
| `DATABASE_URL` | Production database URL for a dedicated login inheriting `amal_app_runtime` |
| `MIGRATION_DATABASE_URL` | Separate privileged migration-only URL; never expose to the API runtime |
| `JWT_ACCESS_SECRET` | Random secret, at least 32 characters |
| `JWT_ISSUER` | `https://api.amal.et` |
| `JWT_AUDIENCE` | `amal-platform` |
| `CORS_ALLOWED_ORIGINS` | `https://amal.et` (add `https://www.amal.et` only if that origin is used) |

The application runtime must never connect as the migration owner. The migration CLI requires `MIGRATION_DATABASE_URL` and uses migration-only connection mode.

## Hosting and domain configuration

- API origin: `https://api.amal.et`.
- Customer menu app: serve `web-menu/`.
- Owner portal: serve `web-owner/` at `/owner/`.
- Rewrite `/m/:slug` to `/web-menu/index.html` while preserving the path.
- Rewrite `/owner` to `/web-owner/index.html`.
- Configure HTTPS and CORS for the actual deployed origin.
- The public menu requires no customer login or app installation.

No hosting provider has been selected or connected for this repository, so these rewrites and DNS records have not been applied.

## Remaining product/integration work

1. Complete live Node-to-Neon runtime and pool-context integration after the Actions secret is configured.
2. Select and configure a verified email delivery provider. Password-reset requests currently return HTTP 503 and do not create an undeliverable token.
3. Add product image upload and business direct-payment profile editing.
4. Configure hosting/DNS/rewrites and perform end-to-end browser tests.
5. Review the old Neon schema mismatch and prepare a separate cutover plan. The old project remains untouched.

## Safety and release status

- Pull request #1 remains draft and unmerged.
- Phase 4.2 is not approved for production.
- No production database has been modified.
- No production deployment has been performed.
- The separate Neon validation branch has had idempotent migration 010/011 DDL checks applied directly; those statements remain to be replayed and recorded by the migration runner when migration credentials are configured.


## Live preview status

Ronda could not create a preview for this repository: its detector classifies the repository root as an Android project and explicitly refuses to retry with an app-folder override. The Ronda workspace can see a separate existing project, `abdmesu-maker/amal-platform`, but that is not this feature branch and should not be treated as a preview of the current code.

To preview the current `web-menu/` and `web-owner/` apps in Ronda, grant the Ronda GitHub application access to the repository owner/organization or create a dedicated web-only repository. The Ronda project picker is available in the conversation; no separate repository was created.


## Dependency pin audit

The independent GitHub Actions pin checker found two mutable action tags in `.github/workflows/backend-ci.yml`. Both are now pinned to full commit SHAs:
- `actions/checkout@11bd71901bbe5b1630ceea73d27597364c9af683` (`v4.2.2`)
- `actions/setup-node@49933ea5288caeca8642d1e84afbd3f7d6820020` (`v4.4.0`)

The follow-up audit classified both as full commit SHAs, with zero unresolved references. This is a direct-reference format check; it does not audit transitive dependencies.

## Validation branch observation

A read-only check of `amal-clean-validation / migration-validation-3` confirmed the runtime login role and the one-primary-QR partial unique index. Its `public.schema_migrations` table currently has no rows. Therefore, this branch is not evidence that the Node migration runner has recorded migrations 001–011 there. Do not run the migration runner against this existing schema blindly; use a fresh empty validation branch for a complete migration-runner rehearsal.


## Latest CI confirmation

GitHub Actions run `49921953734` (run #285, pull-request event for the latest handoff commit `904c0a62e482461bcc048882d8613dd298a33c2b`) completed successfully. The backend typecheck/tests, public menu and owner portal JavaScript checks, disposable PostgreSQL 16 migration run, and PostgreSQL tenant/security smoke tests all passed. The optional live Neon runtime test step completed successfully as a workflow step but did not execute its integration assertions because `AMAL_NEON_RUNTIME_DATABASE_URL` is still absent; this run does not establish live Node-to-Neon connectivity.

## Deployment packaging added — CI verification pending

The feature branch now includes a provider-neutral Docker deployment package under deploy/:

- Production Node.js 22 API image with production-only dependencies and the compiled migration runner.
- Caddy web image serving web-menu and web-owner, with routes for amal.et/owner/, amal.et/m/<slug>, and api.amal.et.
- Docker Compose services for the API and HTTPS edge, plus a separately invoked one-shot migration service.
- Production environment template containing placeholders only; deploy/.env.production is ignored by Git.
- Deployment runbook covering DNS, TLS, secret separation, migration rehearsal, readiness checks and browser acceptance tests.

The backend CI workflow now triggers when web-owner/ or deploy/ changes, validates the Compose model and Caddyfile, and builds both production container images. The first run containing these new steps must pass before container packaging is considered verified.

This package does not select a hosting provider, create a server, configure DNS, connect a production database, or deploy the application. The old Neon schema lineage remains unsuitable as a cutover target. Production remains NO-GO until the live Neon runtime test, fresh-schema migration rehearsal, verified email delivery decision, deployed-domain E2E tests, and operational checks pass.

## Container deployment CI result

GitHub Actions run #288 (run ID 49927278741, commit 0eafc8819f0567389b62563740a4e73790c563d3) completed successfully. It passed the backend checks, JavaScript checks for both web clients, migrations 001–011 on disposable PostgreSQL 16, tenant/security smoke tests, Compose configuration validation, Caddyfile validation, and production backend/web Docker image builds. The optional live Neon integration remained skipped because AMAL_NEON_RUNTIME_DATABASE_URL was not configured. The later change to the root Docker ignore file and its workflow trigger is being validated separately; it does not change application code or deployment routing.
