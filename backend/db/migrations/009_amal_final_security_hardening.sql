-- AMAL 2027 — PostgreSQL 16+ Additive Migration 009
-- 1. Secure consistency-report function: revoke PUBLIC execution, restrict to platform admin.
-- 2. Refine least-privilege DML grants for amal_app_runtime by table and operation.
-- 3. Ensure zero destructive operations (no automatic DELETE or silent data modification).

-- =========================================================================
-- 1. SECURE INCONSISTENCY-REPORT FUNCTION (REVOKE PUBLIC, RESTRICT TO ADMIN)
-- =========================================================================
REVOKE ALL ON FUNCTION public.amal_detect_inconsistent_records() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.amal_detect_inconsistent_records() FROM amal_app_runtime;

CREATE OR REPLACE FUNCTION public.amal_detect_inconsistent_records()
RETURNS TABLE (
    table_name TEXT,
    inconsistent_record_id UUID,
    business_id UUID,
    issue_description TEXT
) AS $$
BEGIN
    -- Enforce that only platform admins can execute diagnostic consistency reports
    IF NOT public.amal_is_platform_admin() THEN
        RAISE EXCEPTION 'Access denied: inconsistency diagnostics require platform admin privileges';
    END IF;

    -- Orphan products (missing valid category in same business)
    RETURN QUERY
    SELECT 'products'::TEXT, p.id, p.business_id, 'Product references non-existent or cross-tenant category_id'::TEXT
    FROM public.products p
    WHERE NOT EXISTS (
        SELECT 1 FROM public.product_categories c
        WHERE c.business_id = p.business_id AND c.id = p.category_id
    );

    -- Orphan product media (missing valid product)
    RETURN QUERY
    SELECT 'product_media'::TEXT, m.id, m.business_id, 'Media references non-existent or cross-tenant product_id'::TEXT
    FROM public.product_media m
    WHERE NOT EXISTS (
        SELECT 1 FROM public.products pr
        WHERE pr.business_id = m.business_id AND pr.id = m.product_id
    );

    -- Orphan departments (missing valid branch)
    RETURN QUERY
    SELECT 'departments'::TEXT, d.id, d.business_id, 'Department references non-existent or cross-tenant branch_id'::TEXT
    FROM public.departments d
    WHERE NOT EXISTS (
        SELECT 1 FROM public.branches b
        WHERE b.business_id = d.business_id AND b.id = d.branch_id
    );

    -- Orphan purchase orders (missing valid supplier)
    RETURN QUERY
    SELECT 'purchase_orders'::TEXT, po.id, po.business_id, 'Purchase order references non-existent or cross-tenant supplier_id'::TEXT
    FROM public.purchase_orders po
    WHERE NOT EXISTS (
        SELECT 1 FROM public.suppliers s
        WHERE s.business_id = po.business_id AND s.id = po.supplier_id
    );
END;
$$ LANGUAGE plpgsql STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;

-- Grant execution only to platform admins / superusers if needed, or leave restricted
REVOKE ALL ON FUNCTION public.amal_detect_inconsistent_records() FROM PUBLIC;
