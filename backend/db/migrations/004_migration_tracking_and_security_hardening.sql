-- AMAL 2027 — PostgreSQL 16+ / Neon Additive Security Hardening Migration 004
-- Preserves migrations 001, 002, and 003 without destructive table drops or data loss.
-- Adds: schema_migrations tracking, hardened search_path on SECURITY DEFINER helpers,
--       complete RLS coverage across private/tenant tables, non-destructive policies,
--       and explicit least-privilege grants for amal_app_runtime.

-- 1. MIGRATION VERSION TRACKING TABLE
CREATE TABLE IF NOT EXISTS public.schema_migrations (
    version TEXT PRIMARY KEY,
    filename TEXT NOT NULL,
    checksum_sha256 TEXT NOT NULL,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 2. HARDENED TENANT & SECURITY CONTEXT HELPERS (fixed search_path prevents hijacking)
CREATE OR REPLACE FUNCTION public.amal_current_user_id() RETURNS UUID AS $$
    SELECT NULLIF(pg_catalog.current_setting('app.current_user_id', true), '')::UUID;
$$ LANGUAGE SQL STABLE
SET search_path = pg_catalog, public;

CREATE OR REPLACE FUNCTION public.amal_current_business_id() RETURNS UUID AS $$
    SELECT NULLIF(pg_catalog.current_setting('app.current_business_id', true), '')::UUID;
$$ LANGUAGE SQL STABLE
SET search_path = pg_catalog, public;

CREATE OR REPLACE FUNCTION public.amal_is_platform_admin() RETURNS BOOLEAN AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.users u
        WHERE u.id = public.amal_current_user_id()
          AND u.is_platform_admin = TRUE
          AND u.deleted_at IS NULL
    );
$$ LANGUAGE SQL STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;

CREATE OR REPLACE FUNCTION public.amal_is_active_member(target_business_id UUID) RETURNS BOOLEAN AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.memberships m
        WHERE m.business_id = target_business_id
          AND m.user_id = public.amal_current_user_id()
          AND m.status = 'ACTIVE'
    );
$$ LANGUAGE SQL STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;

CREATE OR REPLACE FUNCTION public.amal_has_active_support_grant(target_business_id UUID) RETURNS BOOLEAN AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.support_requests sr
        WHERE sr.business_id = target_business_id
          AND sr.requester_user_id = public.amal_current_user_id()
          AND sr.approver_user_id IS NOT NULL
          AND sr.approver_user_id <> sr.requester_user_id
          AND sr.status = 'ACTIVE'
          AND sr.expires_at > pg_catalog.now()
    );
$$ LANGUAGE SQL STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;

-- 3. COMPLETE RLS ENABLEMENT ON REMAINING PRIVATE & TENANT TABLES
ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.users FORCE ROW LEVEL SECURITY;

ALTER TABLE public.auth_sessions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.auth_sessions FORCE ROW LEVEL SECURITY;

ALTER TABLE public.password_reset_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.password_reset_tokens FORCE ROW LEVEL SECURITY;

ALTER TABLE public.organizations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.organizations FORCE ROW LEVEL SECURITY;

ALTER TABLE public.branches ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.branches FORCE ROW LEVEL SECURITY;

ALTER TABLE public.departments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.departments FORCE ROW LEVEL SECURITY;

ALTER TABLE public.invitations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.invitations FORCE ROW LEVEL SECURITY;

ALTER TABLE public.favorites ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.favorites FORCE ROW LEVEL SECURITY;

ALTER TABLE public.subscriptions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.subscriptions FORCE ROW LEVEL SECURITY;

ALTER TABLE public.payment_reviews ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.payment_reviews FORCE ROW LEVEL SECURITY;

ALTER TABLE public.employees ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.employees FORCE ROW LEVEL SECURITY;

ALTER TABLE public.schedules ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.schedules FORCE ROW LEVEL SECURITY;

ALTER TABLE public.attendance ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.attendance FORCE ROW LEVEL SECURITY;

ALTER TABLE public.order_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.order_items FORCE ROW LEVEL SECURITY;

ALTER TABLE public.inventory_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.inventory_items FORCE ROW LEVEL SECURITY;

ALTER TABLE public.suppliers ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.suppliers FORCE ROW LEVEL SECURITY;

ALTER TABLE public.purchase_orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.purchase_orders FORCE ROW LEVEL SECURITY;

ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notifications FORCE ROW LEVEL SECURITY;

ALTER TABLE public.support_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.support_requests FORCE ROW LEVEL SECURITY;

ALTER TABLE public.audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.audit_logs FORCE ROW LEVEL SECURITY;

-- 4. GRANULAR POLICIES FOR PREVIOUSLY POLICY-LESS OR OVERBROAD TABLES
-- Users: self-read/update only (platform admins use explicit metadata queries)
CREATE POLICY users_self_select ON public.users
    FOR SELECT USING (id = public.amal_current_user_id() OR public.amal_is_platform_admin());

CREATE POLICY users_self_update ON public.users
    FOR UPDATE USING (id = public.amal_current_user_id())
    WITH CHECK (id = public.amal_current_user_id());

-- Sessions & Password resets: strict user ownership
CREATE POLICY auth_sessions_self ON public.auth_sessions
    FOR SELECT USING (user_id = public.amal_current_user_id());

CREATE POLICY auth_sessions_self_modify ON public.auth_sessions
    FOR UPDATE USING (user_id = public.amal_current_user_id())
    WITH CHECK (user_id = public.amal_current_user_id());

CREATE POLICY password_reset_self ON public.password_reset_tokens
    FOR SELECT USING (user_id = public.amal_current_user_id());

-- Memberships (RLS was enabled in 002 with no policy)
CREATE POLICY memberships_read_scoped ON public.memberships
    FOR SELECT USING (
        user_id = public.amal_current_user_id()
        OR (business_id IS NOT NULL AND public.amal_is_active_member(business_id))
    );

-- QR Scan events (RLS was enabled in 002 with no policy)
CREATE POLICY qr_scans_tenant_select ON public.qr_scan_events
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );

CREATE POLICY qr_scans_public_insert ON public.qr_scan_events
    FOR INSERT WITH CHECK (TRUE);

-- Reservations (RLS was enabled in 002 with no policy)
CREATE POLICY reservations_scoped_select ON public.reservations
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR customer_user_id = public.amal_current_user_id()
    );

CREATE POLICY reservations_scoped_insert ON public.reservations
    FOR INSERT WITH CHECK (
        public.amal_is_active_member(business_id)
        OR customer_user_id = public.amal_current_user_id()
    );

CREATE POLICY reservations_tenant_update ON public.reservations
    FOR UPDATE USING (public.amal_is_active_member(business_id))
    WITH CHECK (public.amal_is_active_member(business_id));

-- Replace unsafe FOR ALL on payment_submissions & businesses & orders to prevent destructive deletes
DROP POLICY IF EXISTS tenant_modify_businesses ON public.businesses;
CREATE POLICY tenant_insert_businesses ON public.businesses
    FOR INSERT WITH CHECK (owner_user_id = public.amal_current_user_id());
CREATE POLICY tenant_update_businesses ON public.businesses
    FOR UPDATE USING (owner_user_id = public.amal_current_user_id())
    WITH CHECK (owner_user_id = public.amal_current_user_id());

DROP POLICY IF EXISTS tenant_iso_payments ON public.payment_submissions;
CREATE POLICY tenant_select_payments ON public.payment_submissions
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_is_platform_admin()
    );
CREATE POLICY tenant_insert_payments ON public.payment_submissions
    FOR INSERT WITH CHECK (
        public.amal_is_active_member(business_id)
        AND submitted_by_user_id = public.amal_current_user_id()
    );

DROP POLICY IF EXISTS tenant_iso_orders ON public.orders;
CREATE POLICY tenant_select_orders ON public.orders
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR customer_user_id = public.amal_current_user_id()
    );
CREATE POLICY tenant_insert_orders ON public.orders
    FOR INSERT WITH CHECK (
        public.amal_is_active_member(business_id)
        OR customer_user_id = public.amal_current_user_id()
    );
CREATE POLICY tenant_update_orders ON public.orders
    FOR UPDATE USING (public.amal_is_active_member(business_id))
    WITH CHECK (public.amal_is_active_member(business_id));

-- Organizations, branches, departments, invitations, favorites, subscriptions, reviews, notifications, support, audit
CREATE POLICY org_owner_scoped ON public.organizations
    FOR ALL USING (owner_user_id = public.amal_current_user_id())
    WITH CHECK (owner_user_id = public.amal_current_user_id());

CREATE POLICY branches_tenant_scoped ON public.branches
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY branches_tenant_insert ON public.branches
    FOR INSERT WITH CHECK (public.amal_is_active_member(business_id));
CREATE POLICY branches_tenant_update ON public.branches
    FOR UPDATE USING (public.amal_is_active_member(business_id))
    WITH CHECK (public.amal_is_active_member(business_id));

CREATE POLICY departments_tenant_scoped ON public.departments
    FOR SELECT USING (public.amal_is_active_member(business_id));

CREATE POLICY invitations_tenant_scoped ON public.invitations
    FOR SELECT USING (public.amal_is_active_member(business_id));

CREATE POLICY favorites_self_scoped ON public.favorites
    FOR ALL USING (user_id = public.amal_current_user_id())
    WITH CHECK (user_id = public.amal_current_user_id());

CREATE POLICY subscriptions_scoped ON public.subscriptions
    FOR SELECT USING (
        (business_id IS NOT NULL AND public.amal_is_active_member(business_id))
        OR public.amal_is_platform_admin()
    );

CREATE POLICY payment_reviews_admin ON public.payment_reviews
    FOR SELECT USING (public.amal_is_platform_admin());

CREATE POLICY employees_tenant ON public.employees
    FOR SELECT USING (public.amal_is_active_member(business_id));

CREATE POLICY schedules_tenant ON public.schedules
    FOR SELECT USING (public.amal_is_active_member(business_id));

CREATE POLICY attendance_tenant ON public.attendance
    FOR SELECT USING (public.amal_is_active_member(business_id));

CREATE POLICY order_items_scoped ON public.order_items
    FOR SELECT USING (
        EXISTS (
            SELECT 1 FROM public.orders o
            WHERE o.id = order_id
              AND (public.amal_is_active_member(o.business_id) OR o.customer_user_id = public.amal_current_user_id())
        )
    );

CREATE POLICY inventory_tenant ON public.inventory_items
    FOR SELECT USING (public.amal_is_active_member(business_id));

CREATE POLICY suppliers_tenant ON public.suppliers
    FOR SELECT USING (public.amal_is_active_member(business_id));

CREATE POLICY purchase_orders_tenant ON public.purchase_orders
    FOR SELECT USING (public.amal_is_active_member(business_id));

CREATE POLICY notifications_self ON public.notifications
    FOR ALL USING (user_id = public.amal_current_user_id())
    WITH CHECK (user_id = public.amal_current_user_id());

CREATE POLICY support_requests_admin ON public.support_requests
    FOR SELECT USING (public.amal_is_platform_admin());
CREATE POLICY support_requests_admin_insert ON public.support_requests
    FOR INSERT WITH CHECK (
        public.amal_is_platform_admin()
        AND requester_user_id = public.amal_current_user_id()
    );
CREATE POLICY support_requests_admin_update ON public.support_requests
    FOR UPDATE USING (
        public.amal_is_platform_admin()
        AND requester_user_id <> public.amal_current_user_id()
    )
    WITH CHECK (
        public.amal_is_platform_admin()
        AND approver_user_id = public.amal_current_user_id()
        AND approver_user_id <> requester_user_id
    );

-- Audit logs: append-only for runtime, read-only for platform admins / scoped tenant
CREATE POLICY audit_logs_append_only ON public.audit_logs
    FOR INSERT WITH CHECK (TRUE);
CREATE POLICY audit_logs_read ON public.audit_logs
    FOR SELECT USING (
        public.amal_is_platform_admin()
        OR (business_id IS NOT NULL AND public.amal_is_active_member(business_id))
    );

-- 5. LEAST-PRIVILEGE DATABASE GRANTS FOR amal_app_runtime
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO amal_app_runtime;

REVOKE ALL ON ALL TABLES IN SCHEMA public FROM PUBLIC;
REVOKE ALL ON ALL FUNCTIONS IN SCHEMA public FROM PUBLIC;

GRANT SELECT ON public.public_storefronts TO amal_app_runtime;
GRANT SELECT ON public.business_categories, public.roles, public.permissions, public.role_permissions, public.entitlement_configs TO amal_app_runtime;

GRANT SELECT, INSERT, UPDATE ON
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
