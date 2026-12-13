-- AMAL 2027 — PostgreSQL 16+ Additive Migration 008
-- 1. Explicit least-privilege table grants (excluding schema_migrations from runtime role).
-- 2. Non-destructive data inconsistency report function instead of automatic deletions.

-- =========================================================================
-- 1. EXPLICIT LEAST-PRIVILEGE GRANTS FOR amal_app_runtime
-- =========================================================================
-- Revoke broad default privileges if any
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM amal_app_runtime;

-- Grant DML selectively on operational tables only (excluding schema_migrations)
GRANT SELECT, INSERT, UPDATE, DELETE ON
    public.users,
    public.auth_sessions,
    public.password_reset_tokens,
    public.organizations,
    public.business_categories,
    public.businesses,
    public.branches,
    public.departments,
    public.roles,
    public.permissions,
    public.role_permissions,
    public.memberships,
    public.invitations,
    public.product_categories,
    public.products,
    public.product_media,
    public.qr_records,
    public.qr_scan_events,
    public.favorites,
    public.entitlement_configs,
    public.subscriptions,
    public.payment_submissions,
    public.payment_reviews,
    public.employees,
    public.schedules,
    public.attendance,
    public.orders,
    public.order_items,
    public.reservations,
    public.inventory_items,
    public.suppliers,
    public.purchase_orders,
    public.expenses,
    public.notifications,
    public.support_requests,
    public.audit_logs
TO amal_app_runtime;

-- Explicitly ensure schema_migrations is inaccessible to runtime role (migration boundary)
REVOKE ALL ON public.schema_migrations FROM amal_app_runtime;

-- =========================================================================
-- 2. NON-DESTRUCTIVE DATA INCONSISTENCY DETECTION REPORT FUNCTION
-- =========================================================================
CREATE OR REPLACE FUNCTION public.amal_detect_inconsistent_records()
RETURNS TABLE (
    table_name TEXT,
    inconsistent_record_id UUID,
    business_id UUID,
    issue_description TEXT
) AS $$
BEGIN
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
