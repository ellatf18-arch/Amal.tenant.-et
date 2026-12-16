-- AMAL 2027 — PostgreSQL 16+ Migration 007
-- Non-destructive FK precheck and runtime-role hardening.
-- This migration MUST NOT delete or silently modify tenant business records.
--
-- Migration 006 performs a fail-closed, read-only precheck before adding
-- composite foreign keys. Migration 008 also defines a non-destructive
-- inconsistency report for databases where its migration can be applied.
-- Resolve reported rows only through separately reviewed, backup-protected
-- repairs. This migration never deletes or silently modifies tenant records.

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

-- No diagnostic function is created here. Connection GUCs are not identity proof.
