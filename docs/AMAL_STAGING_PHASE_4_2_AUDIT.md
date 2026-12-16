# AMAL staging and Phase 4.2 security audit

**Audit date:** 2026-12-16  
**Repository baseline:** `main` at `04f16b34378aa14a4fef4409bab325079b6dd686`  
**Neon project:** `my-neon-project` (`calm-silence-00307864`)  
**Database branch inspected:** `amal-staging` (`br-broad-moon-awxhzov2`)  
**Scope:** Read-only source and staging catalog inspection. No database writes or production changes.

## Executive result

**Phase 4.2 is not approved.** The connected Neon staging database and the current backend migration runner do not share the same migration-history contract or apparent schema generation. Do not run the repository migration chain against this branch until the mismatch is reconciled.

## Confirmed findings

### 1. Migration-history contract mismatch — release blocker

The backend migration runner in `backend/src/db/migrator.ts` expects `public.schema_migrations` columns:

- `version`
- `filename`
- `checksum_sha256`
- `applied_at`

The inspected Neon staging table instead has:

- `filename`
- `checksum`
- `applied_at`

The runner's SELECT for `version` and `checksum_sha256` will fail against the inspected table. Do not alter the existing table or invent migration history to make the runner pass. First identify which application/migration lineage owns this database and preserve the existing records.

### 2. Schema-generation mismatch — release blocker

The inspected staging public schema contains tables including `businesses`, `business_memberships`, `menu_categories`, `menu_products`, `qr_codes`, `sessions`, `subscription_payments`, and `users`.

The repository migrations 007–009 refer to a different set of tables, including `products`, `product_categories`, `product_media`, `auth_sessions`, `memberships`, `roles`, `permissions`, `payment_submissions`, and `support_requests`. Several of those names were not present in the staging catalog inspection.

This is evidence of a schema-lineage mismatch, not proof that every migration would fail. A full dependency-by-dependency comparison is required before applying any migration.

### 3. Migration 007 contains destructive cleanup

`backend/db/migrations/007_amal_db_fk_precheck_and_runtime_role_hardening.sql` deletes orphan rows from product, media, department, and purchase-order tables and nullifies some branch references. It must not be run against existing business data without an approved backup, row-level impact report, and data-repair plan.

### 4. Google ID token verification is incomplete

`backend/src/security/authVerifier.ts` parses the Google ID token payload and checks issuer, audience, and expiry, but does not verify the JWT signature using Google's published signing keys or a trusted Google authentication library. Payload parsing alone does not authenticate a Google token. This must be fixed before enabling Google Sign-In in a production environment.

### 5. Session token hash check is fail-open for null hashes

The same verifier only rejects a token-hash mismatch when `session.token_hash` is truthy. A NULL token hash therefore bypasses the comparison. The verifier should fail closed unless a non-null stored hash exactly matches the presented token hash, after confirming the intended session schema and compatibility.

### 6. Existing PostgreSQL integration test is insufficient for Phase 4.2 approval

`backend/test/pg-integration.test.ts` skips when `AMAL_TEST_DATABASE_URL` is absent. When configured, it checks connection identity and only that at least one public table has RLS enabled. It does not verify per-table policies, two-tenant read/write isolation, runtime role privileges, SECURITY DEFINER execution grants, or migration compatibility.

### 7. RLS is present on staging, but policy coverage is not yet approved

The staging catalog contains RLS policies for several business, menu, order, payment, QR, subscription, support, and audit tables. The policies rely on functions in `amal_private`. Their identity source, trust boundary, grants, ownership, and bypass resistance must be tested before treating RLS as a verified tenant-isolation boundary.

## Safe work completed in this branch

- Added a backend CI workflow that installs the locked dependencies, runs TypeScript typechecking, and executes the existing backend test suite on pull requests and relevant branch pushes.
- Added this audit record so the database lineage and security blockers are explicit and reviewable.
- No Neon schema/data was changed.
- No production branch was touched.
- No secrets were added to GitHub.

## Required next gates

1. Identify the intended Neon staging schema lineage and obtain an explicit schema inventory from the matching application revision.
2. Reconcile the migration-history contract without deleting or overwriting existing history.
3. Replace or retire destructive migration 007 with a non-destructive precheck/report and a separately reviewed repair plan.
4. Verify Google ID tokens cryptographically using Google's official verification library or JWKS with key rotation and full claims validation.
5. Make session token-hash validation fail closed and verify session table compatibility.
6. Add real PostgreSQL tests for two independent tenants, every tenant-owned table, read/write denial, runtime-role grants, RLS bypass, and security-definer functions.
7. Run the full migration rehearsal on a disposable Neon branch and inspect the result before any changes to `amal-staging`.
8. Obtain independent Phase 4.2 approval before Phase 5 implementation or any production rollout.

## CI limitations

The new CI workflow deliberately does not connect to Neon and does not claim to run real PostgreSQL integration tests. Those require a dedicated disposable test database and explicit secret provisioning after the schema lineage is resolved.
