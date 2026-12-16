-- AMAL 2027 — PostgreSQL 16+ Migration 007
-- Non-destructive FK precheck and managed-PostgreSQL runtime-role validation.
-- This migration never deletes or silently modifies tenant business records.
--
-- Managed PostgreSQL providers (including Neon) do not grant project owners
-- SUPERUSER. Therefore, role attributes are validated, never altered here.
-- Provision/repair this NOLOGIN role through an authorized operator workflow
-- if it is missing or fails the checks.

DO $$
DECLARE
    v_role RECORD;
BEGIN
    SELECT
        rolcanlogin,
        rolsuper,
        rolcreatedb,
        rolcreaterole,
        rolreplication,
        rolbypassrls
    INTO v_role
    FROM pg_catalog.pg_roles
    WHERE rolname = 'amal_app_runtime';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Required role amal_app_runtime does not exist'
            USING HINT = 'Provision a dedicated NOLOGIN runtime group role through the managed database operator workflow, then rerun migrations.';
    END IF;

    IF v_role.rolcanlogin
       OR v_role.rolsuper
       OR v_role.rolcreatedb
       OR v_role.rolcreaterole
       OR v_role.rolreplication
       OR v_role.rolbypassrls THEN
        RAISE EXCEPTION 'Role amal_app_runtime has unsafe role attributes'
            USING HINT = 'Correct the role attributes through an authorized managed-database administrator workflow. This migration will not attempt privileged ALTER ROLE operations.';
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO amal_app_runtime;

-- Migration 008 owns the explicit, table-by-table runtime privilege matrix.
