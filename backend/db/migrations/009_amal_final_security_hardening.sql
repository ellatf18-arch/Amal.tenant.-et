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


-- =========================================================================
-- 2. PUBLIC DIGITAL-MENU READ POLICIES
-- =========================================================================
-- Public business details are exposed only through this explicit projection.
-- Do not add a public SELECT policy to the businesses base table: it contains
-- owner and operational fields that must remain tenant-scoped.
CREATE OR REPLACE VIEW public.public_storefronts AS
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
    b.direct_bank_notes,
    b.region,
    b.country
FROM public.businesses b
JOIN public.business_categories bc ON bc.id = b.category_id
WHERE b.is_published = TRUE AND b.deleted_at IS NULL;

GRANT SELECT ON public.public_storefronts TO amal_app_runtime;

-- Public menu reads expose only published, non-deleted tenant catalog rows.
-- The API still selects an explicit public DTO; RLS is the row boundary.
DROP POLICY IF EXISTS tenant_select_businesses ON public.businesses;
CREATE POLICY tenant_select_businesses ON public.businesses
    FOR SELECT USING (
        owner_user_id = public.amal_current_user_id()
        OR public.amal_is_active_member(id)
        OR public.amal_has_active_support_grant(id)
    );

CREATE POLICY categories_public_menu_select ON public.product_categories
    FOR SELECT USING (
        is_visible = TRUE
        AND deleted_at IS NULL
        AND EXISTS (
            SELECT 1
            FROM public.public_storefronts s
            WHERE s.business_id = product_categories.business_id
        )
    );

CREATE POLICY products_public_menu_select ON public.products
    FOR SELECT USING (
        is_available = TRUE
        AND deleted_at IS NULL
        AND EXISTS (
            SELECT 1
            FROM public.public_storefronts s
            JOIN public.product_categories c
              ON c.business_id = s.business_id
            WHERE s.business_id = products.business_id
              AND c.id = products.category_id
              AND c.is_visible = TRUE
              AND c.deleted_at IS NULL
        )
    );

CREATE POLICY media_public_menu_select ON public.product_media
    FOR SELECT USING (
        is_primary = TRUE
        AND EXISTS (
            SELECT 1
            FROM public.products p
            JOIN public.public_storefronts s ON s.business_id = p.business_id
            JOIN public.product_categories c
              ON c.business_id = s.business_id AND c.id = p.category_id
            WHERE p.id = product_media.product_id
              AND p.business_id = product_media.business_id
              AND p.is_available = TRUE
              AND p.deleted_at IS NULL
              AND c.is_visible = TRUE
              AND c.deleted_at IS NULL
        )
    );

-- =========================================================================
-- 3. AUTHENTICATION LOOKUP FUNCTIONS (NARROW SECURITY-DEFINER BOUNDARY)
-- =========================================================================
-- Login and password-reset discovery happen before the caller knows a user ID.
-- These exact-match functions expose only the minimum account fields required
-- to the backend runtime role. They are not granted to PUBLIC.
CREATE OR REPLACE FUNCTION public.amal_auth_lookup_user_by_email(p_email TEXT)
RETURNS TABLE (
    id UUID,
    email TEXT,
    password_hash TEXT,
    full_name TEXT,
    is_platform_admin BOOLEAN
) AS $$
    SELECT u.id, u.email, u.password_hash, u.full_name, u.is_platform_admin
    FROM public.users u
    WHERE u.email = pg_catalog.lower(pg_catalog.btrim(p_email))
      AND u.deleted_at IS NULL
    LIMIT 1;
$$ LANGUAGE SQL STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;

CREATE OR REPLACE FUNCTION public.amal_auth_lookup_password_reset(p_token_hash TEXT)
RETURNS TABLE (
    id UUID,
    user_id UUID,
    email TEXT,
    is_platform_admin BOOLEAN
) AS $$
    SELECT prt.id, prt.user_id, u.email, u.is_platform_admin
    FROM public.password_reset_tokens prt
    JOIN public.users u ON u.id = prt.user_id
    WHERE prt.token_hash = p_token_hash
      AND prt.used_at IS NULL
      AND prt.expires_at > pg_catalog.now()
      AND u.deleted_at IS NULL
    LIMIT 1;
$$ LANGUAGE SQL STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;

REVOKE ALL ON FUNCTION public.amal_auth_lookup_user_by_email(TEXT) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.amal_auth_lookup_password_reset(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.amal_auth_lookup_user_by_email(TEXT) TO amal_app_runtime;
GRANT EXECUTE ON FUNCTION public.amal_auth_lookup_password_reset(TEXT) TO amal_app_runtime;

-- =========================================================================
-- 4. SELF-REGISTRATION INSERT POLICY
-- =========================================================================
-- The backend generates a fresh UUID and sets it as transaction-local identity
-- before inserting. Users cannot self-assign platform-admin or deleted status.
CREATE POLICY users_self_insert ON public.users
    FOR INSERT WITH CHECK (
        id = public.amal_current_user_id()
        AND is_platform_admin = FALSE
        AND deleted_at IS NULL
    );


-- =========================================================================
-- 5. AUDIT LOG INSERTS MUST MATCH THE VERIFIED ACTOR/TENANT CONTEXT
-- =========================================================================
DROP POLICY IF EXISTS audit_logs_append_only ON public.audit_logs;
CREATE POLICY audit_logs_append_only ON public.audit_logs
    FOR INSERT WITH CHECK (
        actor_user_id = public.amal_current_user_id()
        AND actor_email = (
            SELECT u.email
            FROM public.users u
            WHERE u.id = public.amal_current_user_id()
        )
        AND (
            business_id IS NULL
            OR public.amal_is_active_member(business_id)
            OR public.amal_has_active_support_grant(business_id)
            OR public.amal_is_platform_admin()
        )
    );
