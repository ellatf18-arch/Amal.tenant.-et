-- AMAL 2027 — PostgreSQL 16+ Additive Migration 007
-- Pre-check and cleanup for foreign key consistency and runtime role hardening.

-- =========================================================================
-- 1. DATA INTEGRITY PRE-CHECKS & ORPHAN CLEANUP BEFORE COMPOSITE FK ENFORCEMENT
-- =========================================================================
DO $$
BEGIN
    -- Clean up orphan products referencing non-existent categories within the same business
    DELETE FROM public.products p
    WHERE NOT EXISTS (
        SELECT 1 FROM public.product_categories c
        WHERE c.business_id = p.business_id AND c.id = p.category_id
    );

    -- Clean up orphan product media referencing non-existent products
    DELETE FROM public.product_media m
    WHERE NOT EXISTS (
        SELECT 1 FROM public.products pr
        WHERE pr.business_id = m.business_id AND pr.id = m.product_id
    );

    -- Clean up orphan departments referencing non-existent branches
    DELETE FROM public.departments d
    WHERE NOT EXISTS (
        SELECT 1 FROM public.branches b
        WHERE b.business_id = d.business_id AND b.id = d.branch_id
    );

    -- Clean up orphan purchase orders referencing non-existent suppliers
    DELETE FROM public.purchase_orders po
    WHERE NOT EXISTS (
        SELECT 1 FROM public.suppliers s
        WHERE s.business_id = po.business_id AND s.id = po.supplier_id
    );

    -- Nullify branch_id for employees referencing non-existent branches
    UPDATE public.employees e
    SET branch_id = NULL
    WHERE branch_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.branches b
          WHERE b.business_id = e.business_id AND b.id = e.branch_id
      );

    -- Nullify branch_id for qr_records referencing non-existent branches
    UPDATE public.qr_records qr
    SET branch_id = NULL
    WHERE branch_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.branches b
          WHERE b.business_id = qr.business_id AND b.id = qr.branch_id
      );
END
$$;

-- =========================================================================
-- 2. RUNTIME ROLE LEAST-PRIVILEGE GRANTS & VERIFICATION HELPER
-- =========================================================================
-- Ensure amal_app_runtime role exists and has DML privileges without DDL or superuser rights
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'amal_app_runtime') THEN
        CREATE ROLE amal_app_runtime NOLOGIN INHERIT;
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO amal_app_runtime;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO amal_app_runtime;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO amal_app_runtime;

-- Helper to inspect current runtime security connection context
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
$$ LANGUAGE SQL STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;
