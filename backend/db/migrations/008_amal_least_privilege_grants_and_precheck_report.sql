-- AMAL 2027 — PostgreSQL 16+ Migration 008
-- Explicit operation-scoped runtime grants and non-destructive inconsistency report.
-- This migration intentionally excludes account-security and administrative
-- tables from blanket DML. RLS policies remain mandatory; grants alone do not
-- establish tenant isolation.

-- =========================================================================
-- 1. EXPLICIT LEAST-PRIVILEGE GRANTS FOR amal_app_runtime
-- =========================================================================
REVOKE ALL ON ALL TABLES IN SCHEMA public FROM amal_app_runtime;
REVOKE ALL ON ALL SEQUENCES IN SCHEMA public FROM amal_app_runtime;

-- Account identity: use column-level writes so the runtime role cannot
-- promote users, clear deletion markers, or rewrite session/reset ownership.
GRANT SELECT ON public.users, public.auth_sessions, public.password_reset_tokens TO amal_app_runtime;
GRANT INSERT (id, email, password_hash, auth_provider, google_sub, full_name, phone, preferred_language, email_verified_at)
    ON public.users TO amal_app_runtime;
GRANT UPDATE (password_hash, full_name, phone, preferred_language, email_verified_at, updated_at)
    ON public.users TO amal_app_runtime;

-- Sessions are issued/revoked by server code; no direct DELETE or ownership change.
GRANT INSERT (id, user_id, token_hash, refresh_token_hash, device_label, source_ip, expires_at)
    ON public.auth_sessions TO amal_app_runtime;
GRANT UPDATE (token_hash, refresh_token_hash, expires_at, revoked_at)
    ON public.auth_sessions TO amal_app_runtime;

-- Reset tokens can be created and consumed, but their owner/hash/expiry cannot be rewritten.
GRANT INSERT (user_id, token_hash, expires_at)
    ON public.password_reset_tokens TO amal_app_runtime;
GRANT UPDATE (used_at) ON public.password_reset_tokens TO amal_app_runtime;

-- Tenant and membership administration: no tenant-wide DELETE.
GRANT SELECT, INSERT, UPDATE ON
    public.organizations,
    public.businesses,
    public.branches,
    public.departments,
    public.memberships,
    public.invitations
TO amal_app_runtime;

-- Reference/configuration tables are read-only to the runtime role.
GRANT SELECT ON
    public.business_categories,
    public.roles,
    public.permissions,
    public.role_permissions,
    public.entitlement_configs
TO amal_app_runtime;

-- Menu, media and QR operations.
GRANT SELECT, INSERT, UPDATE, DELETE ON
    public.product_categories,
    public.products,
    public.product_media,
    public.qr_records
TO amal_app_runtime;
GRANT SELECT, INSERT ON public.qr_scan_events TO amal_app_runtime;

-- Customer and operational records: no blanket DELETE on orders/reservations.
GRANT SELECT, INSERT, UPDATE ON
    public.orders,
    public.order_items,
    public.reservations,
    public.employees,
    public.schedules,
    public.attendance,
    public.inventory_items,
    public.suppliers,
    public.purchase_orders,
    public.expenses,
    public.notifications,
    public.support_requests
TO amal_app_runtime;

-- User favorites are user-owned and support explicit removal.
GRANT SELECT, INSERT, DELETE ON public.favorites TO amal_app_runtime;

-- Subscription submissions are append-only from the business runtime.
GRANT SELECT, INSERT ON public.payment_submissions TO amal_app_runtime;
-- Reviews are platform-administration state; runtime may read only.
GRANT SELECT ON public.subscriptions, public.payment_reviews TO amal_app_runtime;

-- Audit is append-only for the application runtime.
GRANT INSERT ON public.audit_logs TO amal_app_runtime;

-- Public storefront reads are intentionally anonymous/read-only at the API layer.
GRANT SELECT ON public.public_storefronts TO amal_app_runtime;

-- Migration metadata is never available to the application runtime.
REVOKE ALL ON public.schema_migrations FROM amal_app_runtime;

-- Sequence access is granted only where identity/serial columns require it.
-- Current schema uses UUID primary keys; no sequence privileges are expected.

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
    RETURN QUERY
    SELECT 'products'::TEXT, p.id, p.business_id,
           'Product references non-existent or cross-tenant category_id'::TEXT
    FROM public.products p
    WHERE NOT EXISTS (
        SELECT 1 FROM public.product_categories c
        WHERE c.business_id = p.business_id AND c.id = p.category_id
    );

    RETURN QUERY
    SELECT 'product_media'::TEXT, m.id, m.business_id,
           'Media references non-existent or cross-tenant product_id'::TEXT
    FROM public.product_media m
    WHERE NOT EXISTS (
        SELECT 1 FROM public.products pr
        WHERE pr.business_id = m.business_id AND pr.id = m.product_id
    );

    RETURN QUERY
    SELECT 'departments'::TEXT, d.id, d.business_id,
           'Department references non-existent or cross-tenant branch_id'::TEXT
    FROM public.departments d
    WHERE d.branch_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.branches b
          WHERE b.business_id = d.business_id AND b.id = d.branch_id
      );

    RETURN QUERY
    SELECT 'purchase_orders'::TEXT, po.id, po.business_id,
           'Purchase order references non-existent or cross-tenant supplier_id'::TEXT
    FROM public.purchase_orders po
    WHERE NOT EXISTS (
        SELECT 1 FROM public.suppliers s
        WHERE s.business_id = po.business_id AND s.id = po.supplier_id
    );

    RETURN QUERY
    SELECT 'employees'::TEXT, e.id, e.business_id,
           'Employee references non-existent or cross-tenant branch_id'::TEXT
    FROM public.employees e
    WHERE e.branch_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.branches b
          WHERE b.business_id = e.business_id AND b.id = e.branch_id
      );

    RETURN QUERY
    SELECT 'qr_records'::TEXT, qr.id, qr.business_id,
           'QR record references non-existent or cross-tenant branch_id'::TEXT
    FROM public.qr_records qr
    WHERE qr.branch_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.branches b
          WHERE b.business_id = qr.business_id AND b.id = qr.branch_id
      );
END;
$$ LANGUAGE plpgsql STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;

-- A SECURITY DEFINER diagnostic is not executable by PUBLIC or the runtime
-- role. A dedicated, independently authenticated admin diagnostic path must
-- be designed and reviewed before any execution grant is added.
REVOKE ALL ON FUNCTION public.amal_detect_inconsistent_records() FROM PUBLIC;
REVOKE ALL ON FUNCTION public.amal_detect_inconsistent_records() FROM amal_app_runtime;
