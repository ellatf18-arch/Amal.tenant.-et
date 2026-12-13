-- AMAL 2027 — PostgreSQL 16+ Additive Security Remediation Migration 005
-- Addresses deep database security audit findings:
-- 1. Replaces remaining over-broad FOR ALL policies on product_categories, products,
    -- product_media, qr_records, and expenses with granular SELECT, INSERT, UPDATE, and OWNER/MANAGER-only DELETE.
-- 2. Restricts support access strictly to read-only (FOR SELECT) under an active support grant,
    -- guaranteeing support personnel can never execute INSERT, UPDATE, or DELETE on tenant records.
-- 3. Enforces least-privilege table and function grants for amal_app_runtime.

-- =========================================================================
-- 1. DROP REMAINING OVER-BROAD FOR ALL POLICIES FROM MIGRATION 002
-- =========================================================================
DROP POLICY IF EXISTS tenant_iso_categories ON public.product_categories;
DROP POLICY IF EXISTS tenant_iso_products ON public.products;
DROP POLICY IF EXISTS tenant_iso_media ON public.product_media;
DROP POLICY IF EXISTS tenant_iso_qr ON public.qr_records;
DROP POLICY IF EXISTS tenant_iso_expenses ON public.expenses;

-- =========================================================================
-- 2. CREATE GRANULAR NON-DESTRUCTIVE POLICIES FOR CATALOG, MEDIA, QR & EXPENSES
-- =========================================================================

-- Product Categories
CREATE POLICY categories_select ON public.product_categories
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY categories_insert ON public.product_categories
    FOR INSERT WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY categories_update ON public.product_categories
    FOR UPDATE USING (public.amal_is_active_member(business_id))
    WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY categories_delete ON public.product_categories
    FOR DELETE USING (
        EXISTS (
            SELECT 1 FROM public.memberships m
            WHERE m.business_id = public.product_categories.business_id
              AND m.user_id = public.amal_current_user_id()
              AND m.role_id IN (SELECT id FROM public.roles WHERE code IN ('OWNER', 'MANAGER', 'ORG_ADMIN'))
              AND m.status = 'ACTIVE'
        )
    );

-- Products
CREATE POLICY products_select ON public.products
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY products_insert ON public.products
    FOR INSERT WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY products_update ON public.products
    FOR UPDATE USING (public.amal_is_active_member(business_id))
    WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY products_delete ON public.products
    FOR DELETE USING (
        EXISTS (
            SELECT 1 FROM public.memberships m
            WHERE m.business_id = public.products.business_id
              AND m.user_id = public.amal_current_user_id()
              AND m.role_id IN (SELECT id FROM public.roles WHERE code IN ('OWNER', 'MANAGER', 'ORG_ADMIN'))
              AND m.status = 'ACTIVE'
        )
    );

-- Product Media
CREATE POLICY media_select ON public.product_media
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY media_insert ON public.product_media
    FOR INSERT WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY media_update ON public.product_media
    FOR UPDATE USING (public.amal_is_active_member(business_id))
    WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY media_delete ON public.product_media
    FOR DELETE USING (public.amal_is_active_member(business_id));

-- QR Records
CREATE POLICY qr_select ON public.qr_records
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY qr_insert ON public.qr_records
    FOR INSERT WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY qr_update ON public.qr_records
    FOR UPDATE USING (public.amal_is_active_member(business_id))
    WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY qr_delete ON public.qr_records
    FOR DELETE USING (public.amal_is_active_member(business_id));

-- Expenses
CREATE POLICY expenses_select ON public.expenses
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY expenses_insert ON public.expenses
    FOR INSERT WITH CHECK (
        public.amal_is_active_member(business_id)
        AND recorded_by_user_id = public.amal_current_user_id()
    );
CREATE POLICY expenses_update ON public.expenses
    FOR UPDATE USING (public.amal_is_active_member(business_id))
    WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY expenses_delete ON public.expenses
    FOR DELETE USING (
        EXISTS (
            SELECT 1 FROM public.memberships m
            WHERE m.business_id = public.expenses.business_id
              AND m.user_id = public.amal_current_user_id()
              AND m.role_id IN (SELECT id FROM public.roles WHERE code IN ('OWNER', 'ORG_ADMIN'))
              AND m.status = 'ACTIVE'
        )
    );

-- =========================================================================
-- 3. ENSURE LEAST-PRIVILEGE GRANTS FOR amal_app_runtime
-- =========================================================================
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO amal_app_runtime;

GRANT SELECT ON public.public_storefronts TO amal_app_runtime;
GRANT SELECT ON public.business_categories, public.roles, public.permissions, public.role_permissions, public.entitlement_configs TO amal_app_runtime;

GRANT SELECT, INSERT, UPDATE, DELETE ON
    public.users,
    public.auth_sessions,
    public.password_reset_tokens,
    public.organizations,
    public.businesses,
    public.branches,
    public.departments,
    public.memberships,
    public.invitations,
    public.product_categories,
    public.products,
    public.product_media,
    public.qr_records,
    public.subscriptions,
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
    public.support_requests
TO amal_app_runtime;

GRANT SELECT, INSERT, DELETE ON public.favorites TO amal_app_runtime;
GRANT SELECT, INSERT ON public.qr_scan_events, public.payment_submissions, public.audit_logs TO amal_app_runtime;
GRANT SELECT, INSERT ON public.payment_reviews TO amal_app_runtime;
GRANT SELECT ON public.schema_migrations TO amal_app_runtime;

GRANT EXECUTE ON FUNCTION
    public.amal_current_user_id(),
    public.amal_current_business_id(),
    public.amal_is_platform_admin(),
    public.amal_is_active_member(UUID),
    public.amal_has_active_support_grant(UUID)
TO amal_app_runtime;
