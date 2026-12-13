-- AMAL 2027 — PostgreSQL 16+ Multi-Tenant Schema Migration 001
-- Target Timezone: Africa/Addis_Ababa | Currency: ETB (integer minor units / santim or integer ETB)

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. USERS & AUTHENTICATION SESSIONS
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email TEXT NOT NULL UNIQUE,
    password_hash TEXT,
    auth_provider TEXT NOT NULL DEFAULT 'EMAIL' CHECK (auth_provider IN ('EMAIL', 'GOOGLE')),
    google_sub TEXT UNIQUE,
    full_name TEXT NOT NULL,
    phone TEXT,
    preferred_language TEXT NOT NULL DEFAULT 'EN' CHECK (preferred_language IN ('EN', 'AM', 'OM')),
    email_verified_at TIMESTAMPTZ,
    is_platform_admin BOOLEAN NOT NULL DEFAULT FALSE,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);

CREATE TABLE auth_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash TEXT NOT NULL UNIQUE,
    refresh_token_hash TEXT UNIQUE,
    device_label TEXT,
    source_ip INET,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE password_reset_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash TEXT NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 2. HIERARCHY: ORGANIZATION -> BUSINESS -> BRANCH -> DEPARTMENT
CREATE TABLE organizations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL,
    slug TEXT NOT NULL UNIQUE,
    owner_user_id UUID NOT NULL REFERENCES users(id),
    country_code TEXT NOT NULL DEFAULT 'ET',
    timezone TEXT NOT NULL DEFAULT 'Africa/Addis_Ababa',
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE business_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code TEXT NOT NULL UNIQUE,
    name_en TEXT NOT NULL,
    name_am TEXT NOT NULL,
    name_om TEXT NOT NULL,
    supports_hotel_ops BOOLEAN NOT NULL DEFAULT FALSE,
    supports_menu_catalog BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0
);

CREATE TABLE businesses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID REFERENCES organizations(id) ON DELETE SET NULL,
    owner_user_id UUID NOT NULL REFERENCES users(id),
    category_id UUID NOT NULL REFERENCES business_categories(id),
    slug TEXT NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9-]+$'),
    name TEXT NOT NULL,
    tagline_en TEXT NOT NULL DEFAULT '',
    tagline_am TEXT NOT NULL DEFAULT '',
    tagline_om TEXT NOT NULL DEFAULT '',
    city TEXT NOT NULL DEFAULT 'Jimma',
    region TEXT NOT NULL DEFAULT 'Oromia',
    country TEXT NOT NULL DEFAULT 'Ethiopia',
    address TEXT NOT NULL,
    opening_hours TEXT NOT NULL DEFAULT '07:00 - 21:00',
    is_open BOOLEAN NOT NULL DEFAULT TRUE,
    phone TEXT NOT NULL,
    whatsapp_handle TEXT,
    telegram_handle TEXT,
    cover_image_url TEXT,
    logo_url TEXT,
    -- Direct customer-to-business payment details (AMAL never processes customer funds)
    direct_telebirr_number TEXT,
    direct_cbe_birr_number TEXT,
    direct_cbe_account TEXT,
    direct_bank_notes TEXT,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    is_demo BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);

CREATE TABLE branches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    code TEXT NOT NULL,
    address TEXT NOT NULL,
    phone TEXT,
    opening_hours TEXT NOT NULL,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (business_id, code)
);

CREATE TABLE departments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    branch_id UUID NOT NULL REFERENCES branches(id) ON DELETE CASCADE,
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    department_type TEXT NOT NULL DEFAULT 'GENERAL',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 3. RBAC: ROLES, PERMISSIONS, MEMBERSHIPS & INVITATIONS
CREATE TABLE roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code TEXT NOT NULL UNIQUE, -- OWNER, MANAGER, MENU_EDITOR, STAFF, ORG_ADMIN, PLATFORM_ADMIN
    scope_type TEXT NOT NULL CHECK (scope_type IN ('ORGANIZATION', 'BUSINESS', 'BRANCH', 'PLATFORM')),
    description TEXT NOT NULL
);

CREATE TABLE permissions (
    code TEXT PRIMARY KEY,
    description TEXT NOT NULL
);

CREATE TABLE role_permissions (
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_code TEXT NOT NULL REFERENCES permissions(code) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_code)
);

CREATE TABLE memberships (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    organization_id UUID REFERENCES organizations(id) ON DELETE CASCADE,
    business_id UUID REFERENCES businesses(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    role_id UUID NOT NULL REFERENCES roles(id),
    status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('PENDING', 'ACTIVE', 'REVOKED')),
    invited_by_user_id UUID REFERENCES users(id),
    revoked_by_user_id UUID REFERENCES users(id),
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (organization_id IS NOT NULL OR business_id IS NOT NULL)
);

CREATE UNIQUE INDEX uq_membership_user_business ON memberships (user_id, business_id) WHERE business_id IS NOT NULL;

CREATE TABLE invitations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    email TEXT NOT NULL,
    role_id UUID NOT NULL REFERENCES roles(id),
    token_hash TEXT NOT NULL UNIQUE,
    invited_by_user_id UUID NOT NULL REFERENCES users(id),
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'REVOKED', 'EXPIRED')),
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 4. DIGITAL MENU, MEDIA & QR MVP TABLES
CREATE TABLE product_categories (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    name_en TEXT NOT NULL,
    name_am TEXT NOT NULL DEFAULT '',
    name_om TEXT NOT NULL DEFAULT '',
    sort_order INT NOT NULL DEFAULT 0,
    is_visible BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);

CREATE TABLE products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES product_categories(id) ON DELETE RESTRICT,
    name_en TEXT NOT NULL,
    name_am TEXT NOT NULL DEFAULT '',
    name_om TEXT NOT NULL DEFAULT '',
    description_en TEXT NOT NULL DEFAULT '',
    description_am TEXT NOT NULL DEFAULT '',
    description_om TEXT NOT NULL DEFAULT '',
    ingredients_text TEXT NOT NULL DEFAULT '',
    variants_text TEXT,
    price_etb_cents BIGINT NOT NULL CHECK (price_etb_cents > 0),
    dietary_tag TEXT NOT NULL DEFAULT 'NONE' CHECK (dietary_tag IN ('NONE', 'FASTING', 'NON_FASTING')),
    is_available BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    deleted_at TIMESTAMPTZ
);

CREATE TABLE product_media (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    product_id UUID NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    media_type TEXT NOT NULL CHECK (media_type IN ('MAIN_IMAGE', 'GALLERY_IMAGE', 'PROMO_VIDEO', 'VIDEO_POSTER')),
    storage_key TEXT NOT NULL,
    cdn_url TEXT NOT NULL,
    thumbnail_url TEXT,
    mime_type TEXT NOT NULL,
    file_size_bytes BIGINT NOT NULL CHECK (file_size_bytes > 0),
    duration_seconds INT,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE qr_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    public_url TEXT NOT NULL,
    label TEXT NOT NULL DEFAULT 'Main Menu QR',
    template_style TEXT NOT NULL DEFAULT 'A4_POSTER',
    total_scans BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE qr_scan_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    qr_record_id UUID REFERENCES qr_records(id) ON DELETE SET NULL,
    selected_language TEXT NOT NULL DEFAULT 'EN',
    scanned_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE favorites (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    product_id UUID REFERENCES products(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, business_id)
);

-- Public Storefront Projection (Zero private stats, plans, or owner PII)
CREATE VIEW public_storefronts AS
SELECT
    b.id AS business_id,
    b.slug,
    b.name,
    b.tagline_en,
    b.tagline_am,
    b.tagline_om,
    bc.code AS category_code,
    bc.name_en AS category_en,
    bc.name_am AS category_am,
    bc.name_om AS category_om,
    b.city,
    b.address,
    b.opening_hours,
    b.is_open,
    b.phone,
    b.whatsapp_handle,
    b.telegram_handle,
    b.cover_image_url,
    b.logo_url,
    b.direct_telebirr_number,
    b.direct_cbe_birr_number,
    b.direct_cbe_account,
    b.direct_bank_notes
FROM businesses b
JOIN business_categories bc ON bc.id = b.category_id
WHERE b.is_published = TRUE AND b.deleted_at IS NULL;

-- 5. SUBSCRIPTIONS, ENTITLEMENTS & MANUAL BANK VERIFICATION
CREATE TABLE entitlement_configs (
    plan_code TEXT PRIMARY KEY CHECK (plan_code IN ('STANDARD', 'PREMIUM', 'PREMIUM_PLUS')),
    display_name TEXT NOT NULL,
    max_products INT NOT NULL,
    max_branches INT NOT NULL,
    max_video_uploads INT NOT NULL,
    custom_qr_branding BOOLEAN NOT NULL,
    orders_module_enabled BOOLEAN NOT NULL,
    hotel_module_enabled BOOLEAN NOT NULL,
    monthly_price_etb_cents BIGINT, -- NULL when pricing is unconfigured / TBD
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE subscriptions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID REFERENCES businesses(id) ON DELETE CASCADE,
    organization_id UUID REFERENCES organizations(id) ON DELETE CASCADE,
    plan_code TEXT NOT NULL REFERENCES entitlement_configs(plan_code),
    status TEXT NOT NULL CHECK (status IN ('ACTIVE', 'GRACE', 'EXPIRED', 'DOWNGRADED')),
    starts_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ,
    grace_until TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (business_id IS NOT NULL OR organization_id IS NOT NULL)
);

CREATE TABLE payment_submissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    submitted_by_user_id UUID NOT NULL REFERENCES users(id),
    requested_plan_code TEXT NOT NULL REFERENCES entitlement_configs(plan_code),
    bank_name TEXT NOT NULL,
    reference_code TEXT NOT NULL,
    amount_etb_cents BIGINT NOT NULL CHECK (amount_etb_cents >= 0),
    receipt_storage_key TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'PENDING_REVIEW' CHECK (status IN ('PENDING_REVIEW', 'APPROVED', 'REJECTED')),
    is_duplicate_reference BOOLEAN NOT NULL DEFAULT FALSE,
    submitted_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE payment_reviews (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    submission_id UUID NOT NULL UNIQUE REFERENCES payment_submissions(id) ON DELETE CASCADE,
    reviewer_user_id UUID NOT NULL REFERENCES users(id),
    decision TEXT NOT NULL CHECK (decision IN ('APPROVED', 'REJECTED')),
    reason TEXT,
    reviewed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 6. FUTURE DOMAIN MODULES (PHASE 4-5 BOUNDARIES: ORDERS, RESERVATIONS, HR, INVENTORY, FINANCE)
CREATE TABLE employees (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE SET NULL,
    department_id UUID REFERENCES departments(id) ON DELETE SET NULL,
    membership_id UUID REFERENCES memberships(id) ON DELETE SET NULL,
    full_name TEXT NOT NULL,
    job_title TEXT NOT NULL,
    employment_status TEXT NOT NULL DEFAULT 'ACTIVE',
    hired_at DATE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE schedules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    employee_id UUID NOT NULL REFERENCES employees(id) ON DELETE CASCADE,
    shift_start TIMESTAMPTZ NOT NULL,
    shift_end TIMESTAMPTZ NOT NULL,
    task_notes TEXT
);

CREATE TABLE attendance (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    employee_id UUID NOT NULL REFERENCES employees(id) ON DELETE CASCADE,
    checked_in_at TIMESTAMPTZ NOT NULL,
    checked_out_at TIMESTAMPTZ
);

CREATE TABLE orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE SET NULL,
    customer_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'CONFIRMED', 'PREPARING', 'READY', 'DELIVERED', 'CANCELLED')),
    total_etb_cents BIGINT NOT NULL CHECK (total_etb_cents >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE order_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id UUID NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    product_id UUID NOT NULL REFERENCES products(id),
    quantity INT NOT NULL CHECK (quantity > 0),
    unit_price_etb_cents BIGINT NOT NULL CHECK (unit_price_etb_cents >= 0)
);

CREATE TABLE reservations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE SET NULL,
    customer_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    reservation_type TEXT NOT NULL DEFAULT 'TABLE' CHECK (reservation_type IN ('TABLE', 'HOTEL_ROOM')),
    party_size INT NOT NULL CHECK (party_size > 0),
    reserved_for TIMESTAMPTZ NOT NULL,
    status TEXT NOT NULL DEFAULT 'REQUESTED' CHECK (status IN ('REQUESTED', 'CONFIRMED', 'CANCELLED', 'COMPLETED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE inventory_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    branch_id UUID REFERENCES branches(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    unit TEXT NOT NULL,
    quantity NUMERIC(12, 3) NOT NULL DEFAULT 0,
    reorder_threshold NUMERIC(12, 3) NOT NULL DEFAULT 0
);

CREATE TABLE suppliers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    name TEXT NOT NULL,
    phone TEXT,
    email TEXT
);

CREATE TABLE purchase_orders (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    supplier_id UUID NOT NULL REFERENCES suppliers(id),
    status TEXT NOT NULL DEFAULT 'DRAFT',
    total_etb_cents BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE expenses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    recorded_by_user_id UUID NOT NULL REFERENCES users(id),
    category TEXT NOT NULL,
    amount_etb_cents BIGINT NOT NULL CHECK (amount_etb_cents >= 0),
    incurred_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    notes TEXT
);

-- 7. NOTIFICATIONS, SUPPORT ACCESS & IMMUTABLE AUDIT LOGS
CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    business_id UUID REFERENCES businesses(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    body TEXT NOT NULL,
    read_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE support_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
    requester_user_id UUID NOT NULL REFERENCES users(id),
    approver_user_id UUID REFERENCES users(id),
    reason TEXT NOT NULL,
    duration_minutes INT NOT NULL CHECK (duration_minutes BETWEEN 5 AND 120),
    status TEXT NOT NULL DEFAULT 'PENDING_APPROVAL' CHECK (status IN ('PENDING_APPROVAL', 'ACTIVE', 'EXPIRED', 'REVOKED')),
    approved_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (approver_user_id IS NULL OR approver_user_id <> requester_user_id)
);

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    actor_email TEXT NOT NULL,
    business_id UUID REFERENCES businesses(id) ON DELETE SET NULL,
    action TEXT NOT NULL,
    target TEXT NOT NULL,
    source_ip INET,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 8. INDEX STRATEGY
CREATE INDEX idx_businesses_slug ON businesses (slug);
CREATE INDEX idx_categories_business_order ON product_categories (business_id, sort_order) WHERE deleted_at IS NULL;
CREATE INDEX idx_products_business_avail ON products (business_id, is_available, sort_order) WHERE deleted_at IS NULL;
CREATE INDEX idx_qr_scans_business_time ON qr_scan_events (business_id, scanned_at DESC);
CREATE INDEX idx_payment_submissions_ref ON payment_submissions (bank_name, reference_code);
CREATE INDEX idx_audit_logs_business_time ON audit_logs (business_id, created_at DESC);
