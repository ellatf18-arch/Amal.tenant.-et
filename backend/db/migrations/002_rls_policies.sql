-- AMAL 2027 — PostgreSQL Row-Level Security (RLS) Migration 002
-- Enforces transaction-local tenant isolation even under connection pooling.

-- Dedicated runtime role that NEVER bypasses RLS policies
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'amal_app_runtime') THEN
        CREATE ROLE amal_app_runtime NOLOGIN NOBYPASSRLS NOSUPERUSER NOCREATEDB NOCREATEROLE;
    END IF;
END $$;

CREATE OR REPLACE FUNCTION amal_current_user_id() RETURNS UUID AS $$
    SELECT NULLIF(current_setting('app.current_user_id', true), '')::UUID;
$$ LANGUAGE SQL STABLE;

CREATE OR REPLACE FUNCTION amal_is_active_member(target_business_id UUID) RETURNS BOOLEAN AS $$
    SELECT EXISTS (
        SELECT 1
        FROM memberships m
        WHERE m.business_id = target_business_id
          AND m.user_id = amal_current_user_id()
          AND m.status = 'ACTIVE'
    );
$$ LANGUAGE SQL STABLE SECURITY DEFINER;

CREATE OR REPLACE FUNCTION amal_has_active_support_grant(target_business_id UUID) RETURNS BOOLEAN AS $$
    SELECT EXISTS (
        SELECT 1
        FROM support_requests sr
        WHERE sr.business_id = target_business_id
          AND sr.requester_user_id = amal_current_user_id()
          AND sr.approver_user_id IS NOT NULL
          AND sr.approver_user_id <> sr.requester_user_id
          AND sr.status = 'ACTIVE'
          AND sr.expires_at > now()
    );
$$ LANGUAGE SQL STABLE SECURITY DEFINER;

-- Enable and FORCE RLS on all private tenant tables
ALTER TABLE businesses ENABLE ROW LEVEL SECURITY;
ALTER TABLE businesses FORCE ROW LEVEL SECURITY;

ALTER TABLE product_categories ENABLE ROW LEVEL SECURITY;
ALTER TABLE product_categories FORCE ROW LEVEL SECURITY;

ALTER TABLE products ENABLE ROW LEVEL SECURITY;
ALTER TABLE products FORCE ROW LEVEL SECURITY;

ALTER TABLE product_media ENABLE ROW LEVEL SECURITY;
ALTER TABLE product_media FORCE ROW LEVEL SECURITY;

ALTER TABLE qr_records ENABLE ROW LEVEL SECURITY;
ALTER TABLE qr_records FORCE ROW LEVEL SECURITY;

ALTER TABLE qr_scan_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE qr_scan_events FORCE ROW LEVEL SECURITY;

ALTER TABLE memberships ENABLE ROW LEVEL SECURITY;
ALTER TABLE memberships FORCE ROW LEVEL SECURITY;

ALTER TABLE payment_submissions ENABLE ROW LEVEL SECURITY;
ALTER TABLE payment_submissions FORCE ROW LEVEL SECURITY;

ALTER TABLE orders ENABLE ROW LEVEL SECURITY;
ALTER TABLE orders FORCE ROW LEVEL SECURITY;

ALTER TABLE reservations ENABLE ROW LEVEL SECURITY;
ALTER TABLE reservations FORCE ROW LEVEL SECURITY;

ALTER TABLE expenses ENABLE ROW LEVEL SECURITY;
ALTER TABLE expenses FORCE ROW LEVEL SECURITY;

-- Policies: only active tenant members (or dual-approved read-only support) may read; only active tenant members may write
CREATE POLICY tenant_select_businesses ON businesses
    FOR SELECT USING (amal_is_active_member(id) OR amal_has_active_support_grant(id));

CREATE POLICY tenant_modify_businesses ON businesses
    FOR ALL USING (owner_user_id = amal_current_user_id())
    WITH CHECK (owner_user_id = amal_current_user_id());

CREATE POLICY tenant_iso_categories ON product_categories
    FOR ALL USING (amal_is_active_member(business_id) OR amal_has_active_support_grant(business_id))
    WITH CHECK (amal_is_active_member(business_id));

CREATE POLICY tenant_iso_products ON products
    FOR ALL USING (amal_is_active_member(business_id) OR amal_has_active_support_grant(business_id))
    WITH CHECK (amal_is_active_member(business_id));

CREATE POLICY tenant_iso_media ON product_media
    FOR ALL USING (amal_is_active_member(business_id) OR amal_has_active_support_grant(business_id))
    WITH CHECK (amal_is_active_member(business_id));

CREATE POLICY tenant_iso_qr ON qr_records
    FOR ALL USING (amal_is_active_member(business_id))
    WITH CHECK (amal_is_active_member(business_id));

CREATE POLICY tenant_iso_payments ON payment_submissions
    FOR ALL USING (amal_is_active_member(business_id))
    WITH CHECK (amal_is_active_member(business_id) AND submitted_by_user_id = amal_current_user_id());

CREATE POLICY tenant_iso_orders ON orders
    FOR ALL USING (amal_is_active_member(business_id) OR customer_user_id = amal_current_user_id())
    WITH CHECK (amal_is_active_member(business_id));

CREATE POLICY tenant_iso_expenses ON expenses
    FOR ALL USING (amal_is_active_member(business_id))
    WITH CHECK (amal_is_active_member(business_id));
