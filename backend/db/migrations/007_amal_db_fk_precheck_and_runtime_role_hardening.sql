-- AMAL 2027 — PostgreSQL 16+ Migration 007
-- Non-destructive FK precheck and runtime-role hardening.
-- This migration MUST NOT delete or silently modify tenant business records.
--
-- Inconsistent rows are reported by migration 008's
-- public.amal_detect_inconsistent_records() function. Resolve any reported
-- rows through a separately reviewed, backup-protected data repair before
-- applying composite foreign-key constraints in migration 006/this release.

-- =========================================================================
-- 1. RUNTIME ROLE: ENFORCE NON-PRIVILEGED GROUP-ROLE ATTRIBUTES
-- =========================================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'amal_app_runtime') THEN
        CREATE ROLE amal_app_runtime
            NOLOGIN
            NOINHERIT
            NOSUPERUSER
            NOCREATEDB
            NOCREATEROLE
            NOREPLICATION
            NOBYPASSRLS;
    ELSE
        ALTER ROLE amal_app_runtime
            NOLOGIN
            NOINHERIT
            NOSUPERUSER
            NOCREATEDB
            NOCREATEROLE
            NOREPLICATION
            NOBYPASSRLS;
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO amal_app_runtime;

-- Do not grant blanket table privileges or broad default privileges here.
-- Migration 008 owns the explicit, table-by-table runtime privilege matrix.

-- =========================================================================
-- 2. OPTIONAL CONNECTION-CONTEXT DIAGNOSTIC
-- =========================================================================
-- This reports connection metadata only. It is not an authentication or
-- authorization primitive; app.* GUC values are caller-controlled unless
-- established by a trusted server-side transaction boundary.
CREATE OR REPLACE FUNCTION public.amal_runtime_security_context()
RETURNS TABLE (
    db_current_user TEXT,
    db_session_user TEXT,
    app_user_id TEXT,
    app_business_id TEXT
) AS $$
    SELECT
        current_user::TEXT,
        session_user::TEXT,
        NULLIF(current_setting('app.current_user_id', true), '')::TEXT,
        NULLIF(current_setting('app.current_business_id', true), '')::TEXT;
$$ LANGUAGE SQL STABLE
SET search_path = pg_catalog, public;

REVOKE ALL ON FUNCTION public.amal_runtime_security_context() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.amal_runtime_security_context() FROM amal_app_runtime;
