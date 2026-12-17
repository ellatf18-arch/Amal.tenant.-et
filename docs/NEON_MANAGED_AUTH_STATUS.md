# AMAL — Neon Managed Better Auth Integration Status

**Repository:** `ellatf18-arch/Amal.tenant.-et`  
**Branch:** `feature/amal-staging-ci-security-audit`  
**Neon project:** `amal-clean-validation` (`flat-wave-45431158`)  
**Neon branch:** `migration-validation-3` (`br-frosty-rice-am1unmtu`)  
**Status:** Provisioned and security-configured for validation; not integrated into the AMAL application.

## Confirmed Neon Auth state

Neon Managed Better Auth was provisioned on the non-production validation branch using the Better Auth provider. Read-only configuration inspection confirmed:

- Email/password authentication is enabled.
- Self-service sign-up is enabled.
- Email verification is required before sign-in.
- Verification emails are sent on sign-up and when an unverified user attempts sign-in.
- The email verification method is OTP; automatic sign-in after verification is enabled.
- Password reset revokes all existing sessions.
- Localhost is allowed for development; no non-local trusted origins are configured.
- Google OAuth credentials are not configured.
- The application name used in auth communications is now **AMAL**.
- The configured sender remains Neon Auth's shared sender, not an AMAL-branded sender.
- These settings were applied successfully using the connected Neon account labelled Primary and then re-read from Neon to verify the persisted values.

The Neon Auth schema is present under `neon_auth`, including `user`, `account`, `session`, `verification`, and organization-related tables.

## Founding test identities — validation branch only

Two Neon Auth identities were created and assigned Neon Auth's `admin` role:

| Email | Neon Auth user ID | Neon Auth role | Email verified |
|---|---|---|---|
| `ella.tf18@gmail.com` | `b27e1ee8-dcc2-4e09-a3a0-1671765d7cad` | `admin` | No |
| `sallahseyf@gmail.com` | `78f93490-7792-42c0-91b8-22754b3d8bd8` | `admin` | No |

These were created administratively by the Neon integration, not through the public email/password sign-up flow. No password was set by that operation. These existing administrative identities do not yet have a demonstrated email/password credential, and no successful password sign-in or authenticated session read-back has been demonstrated. Since email verification is now required, each account must complete a supported verification/password setup flow before it can sign in.

A read-only join against AMAL's `public.users` and `public.memberships` tables confirmed that neither identity currently has an AMAL application user record or active business membership. Their Neon Auth `admin` role does **not** automatically grant AMAL's `is_platform_admin` flag, `PLATFORM_ADMIN` application role, or a business `OWNER` membership.

## Existing AMAL authentication architecture

The current backend still uses its own authentication implementation:

- HMAC HS256 access tokens.
- `public.auth_sessions` for hashed session tokens and revocation/expiry.
- `public.users` for application identities.
- Scrypt password hashes.
- An authorization principal carrying user ID, email, platform-admin status, and session ID.
- Business/organization memberships and PostgreSQL RLS for tenant authorization.

The repository does not yet include the Neon Managed Better Auth SDK. The current owner portal is vanilla JavaScript rather than a React application.

## Required integration design

Do not add a second, disconnected login system and do not treat Neon Auth's global `admin` role as an AMAL authorization grant.

The integration must be implemented as a deliberate identity-provider migration:

1. Add the supported Neon Auth JavaScript SDK to the existing owner portal and implement email/password sign-up, sign-in, sign-out, session restoration, and current-user display. Do not expose database credentials or server secrets in browser code.
2. Add backend verification for Neon-issued bearer tokens using the branch's published JWKS and strict issuer/audience/expiry checks. Confirm the actual token format and claims from a real SDK session before implementation; do not assume every Better Auth session token is a JWT.
3. Map the verified Neon subject to one stable AMAL `public.users.id`. Prefer the same UUID only after verifying subject semantics. Do not silently link accounts by an unverified email address.
4. Create or reconcile the AMAL application user through a server-controlled, idempotent synchronization path. Preserve email-verification state and account-disabled/deleted status.
5. Preserve the existing `AuthPrincipal`, workspace selection, membership checks, role checks, RLS transaction context, and session-revocation behavior. Define and test how Neon session revocation is enforced by AMAL APIs.
6. Grant platform administration only through an explicit, auditable AMAL-side authorization policy. The two founding accounts may be allowlisted as platform administrators after the integration and identity mapping are tested. Never infer platform-admin rights solely from a client-supplied role or an email string.
7. Business `OWNER` access requires a real business/organization and explicit active membership. Do not fabricate a business or attach owner memberships to an arbitrary pilot tenant.
8. Configure trusted origins only for confirmed development and production origins. Do not add a production origin before the application is deployed there.
9. Configure email verification and password-reset delivery, then test actual inbox delivery. Do not treat an unverified administrative user record as a completed signup.
10. Add integration tests for valid/invalid signatures, expired tokens, wrong issuer/audience, unknown users, account suspension, session revocation, cross-tenant access, and platform-admin authorization.

## Current blockers and evidence gaps

- No Neon CLI command was run in a shell; the available session did not provide a terminal for `npm install`, `neon init`, or `neon deploy`.
- No SDK dependency has been installed in the repository.
- No frontend or backend authentication integration code has been committed.
- No real user has completed email/password signup, password login, or current-session read-back.
- No AMAL user records or owner memberships have been provisioned for these two identities.
- Email-verification settings were successfully strengthened and verified on the validation branch. A previous 401 was resolved by using the connected Neon account labelled Primary.
- The live Neon runtime database URL is not configured as a GitHub Actions secret; never use the privileged database-owner credential for CI.
- No production database, production domain, or deployed application was changed.

## Safe implementation order

1. Reauthorize the Neon integration if the user wants the failed auth-configuration update retried; do not repeatedly retry the same 401.
2. Confirm the real frontend origin(s) and configure trusted origins for the validation environment.
3. Implement the vanilla-JavaScript auth client and backend token-verification adapter on this feature branch.
4. Add a server-side, idempotent Neon-to-AMAL identity synchronization path.
5. Add the two founding users to the AMAL platform-admin allowlist through a reviewed migration or equivalent server-side policy, after verified identity mapping.
6. Create business-owner memberships only for explicitly identified businesses.
7. Run unit, integration, RLS, and end-to-end tests against a disposable validation database and the Neon validation branch.
8. Only after successful validation, prepare a separate production rollout plan. No production deployment or migration is authorized by this status document.

## References

- Neon Managed Better Auth and Data API SDK: https://neon.com/docs/reference/javascript-sdk
- Neon Managed Better Auth quickstart and trusted origins: https://neon.com/docs/auth/quick-start/tanstack-router
- Neon guide for verifying Managed Better Auth tokens with JWKS: https://neon.com/guides/llm-proxy-neon-functions


## Validation-branch schema review (2026-12-17)

A fresh read-only inspection of the actual Neon validation branch confirmed the following AMAL schema constraints:

- `public.users.id` is a UUID primary key; `email` is unique; `password_hash` is nullable; `auth_provider` currently accepts only `EMAIL` or `GOOGLE`; `google_sub` is separately unique; and `is_platform_admin` is an AMAL-owned boolean.
- `public.auth_sessions` stores AMAL session IDs, user IDs, SHA-256 token hashes, expiry, and revocation state. Its `user_id` references `public.users(id)`.
- `public.memberships` references AMAL users and roles, and enforces active/revoked/pending state. Business and organization membership are separate from identity-provider accounts.
- `public.roles` has explicit scope types: organization, business, branch, and platform.
- Neon Auth has its own `neon_auth.user` and `neon_auth.session` tables. The Neon user ID is a UUID, but there is no existing foreign-key relationship from AMAL users to Neon Auth users.
- The validation branch currently contains no AMAL user records for the two founding Neon identities and no active memberships for them (confirmed by the earlier read-only join).

### Integration consequence

Do **not** copy a Neon subject directly into `public.users.id` or add `NEON` to the existing `auth_provider` check constraint as a shortcut. The safer extensible design is a dedicated provider-identity mapping table with:

- an AMAL `user_id` foreign key to `public.users(id)`;
- a provider key (initially `NEON_BETTER_AUTH`);
- the immutable external subject (`neon_auth.user.id` / verified JWT `sub`);
- a unique constraint on (provider, external subject);
- timestamps and an explicit verified/linking audit trail.

This keeps AMAL's internal user ID stable, allows future identity providers, and prevents an unverified matching email from silently taking over an existing AMAL account. A first-time signup should create the AMAL user and provider link in one server-controlled transaction only after the Neon token has been cryptographically verified and the email-verification policy is satisfied.

The AMAL platform-admin decision must remain separate from Neon Auth's `role = admin`. A reviewed AMAL-side allowlist or platform-scoped role assignment should bind to the verified provider subject and resulting AMAL user ID, with audit logging. Business-owner access remains a separate membership grant.

### Runtime integration constraints confirmed

The backend verifier currently accepts only AMAL-issued HS256 tokens and requires an AMAL `auth_sessions` row. It then loads `public.users` using the token subject as the AMAL user UUID. A Neon JWT cannot be passed through this verifier unchanged: its subject is a Neon identity, not an AMAL user, and its claims do not satisfy the existing AMAL token contract. The integration therefore needs a separate Neon token verifier/adapter that maps a verified Neon subject to the AMAL principal, while preserving the existing tenant membership resolver and RLS context.

The owner portal is static vanilla JavaScript (`web-owner/app.js`, `index.html`, `styles.css`); there is no existing frontend package manifest in `web-owner`. The backend is TypeScript/Node and currently has no Neon Auth SDK dependency. Any SDK addition must fit the existing static asset build/serving process rather than assuming a React/Vite app.

These findings are based on read-only schema and repository inspection. No SQL writes, migrations, application-code changes, or deployment actions were performed as part of this review.
