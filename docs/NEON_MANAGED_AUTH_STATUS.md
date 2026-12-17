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
