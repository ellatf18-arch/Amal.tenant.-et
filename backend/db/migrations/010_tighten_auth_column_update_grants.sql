-- AMAL 2027 — PostgreSQL 16+ Additive Security Migration 010
-- Remove account/session column updates that are not used by the current API.
-- Runtime can set email_verified_at only when creating a verified Google account;
-- it cannot change verification state on an existing account.
-- Session token hashes and expiry are immutable after issuance; runtime may revoke.

REVOKE UPDATE (email_verified_at)
    ON public.users FROM amal_app_runtime;

REVOKE UPDATE (token_hash, refresh_token_hash, expires_at)
    ON public.auth_sessions FROM amal_app_runtime;
