-- AMAL 2027 — PostgreSQL 16+ Additive Security Correction Migration 006
-- Addresses Phase 4.2 Correction requirements:
-- 1. Role-based granular permissions: MENU_EDITOR, MANAGER, OWNER, ORG_ADMIN scoping for insert/update/delete.
-- 2. Strict read-only enforcement for support access across all tenant tables.
-- 3. Composite unique keys and composite foreign keys enforcing same-tenant consistency.
-- 4. Safe server-controlled session, password reset, audit, and membership security policies.

-- =========================================================================
-- 1. DROP PREVIOUS CATALOG/EXPENSE POLICIES TO REPLACE WITH ROLE-SCOPED CONTROLS
-- =========================================================================
DROP POLICY IF EXISTS categories_select ON public.product_categories;
DROP POLICY IF EXISTS categories_insert ON public.product_categories;
DROP POLICY IF EXISTS categories_update ON public.product_categories;
DROP POLICY IF EXISTS categories_delete ON public.product_categories;

DROP POLICY IF EXISTS products_select ON public.products;
DROP POLICY IF EXISTS products_insert ON public.products;
DROP POLICY IF EXISTS products_update ON public.products;
DROP POLICY IF EXISTS products_delete ON public.products;

DROP POLICY IF EXISTS media_select ON public.product_media;
DROP POLICY IF EXISTS media_insert ON public.product_media;
DROP POLICY IF EXISTS media_update ON public.product_media;
DROP POLICY IF EXISTS media_delete ON public.product_media;

DROP POLICY IF EXISTS qr_select ON public.qr_records;
DROP POLICY IF EXISTS qr_insert ON public.qr_records;
DROP POLICY IF EXISTS qr_update ON public.qr_records;
DROP POLICY IF EXISTS qr_delete ON public.qr_records;

DROP POLICY IF EXISTS expenses_select ON public.expenses;
DROP POLICY IF EXISTS expenses_insert ON public.expenses;
DROP POLICY IF EXISTS expenses_update ON public.expenses;
DROP POLICY IF EXISTS expenses_delete ON public.expenses;

-- =========================================================================
-- 2. ROLE-BASED POLICY DEFINITIONS
-- =========================================================================

-- Helper to check if current user holds specific business role code(s)
CREATE OR REPLACE FUNCTION public.amal_user_has_role(target_business_id UUID, allowed_role_codes TEXT[]) RETURNS BOOLEAN AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.memberships m
        JOIN public.roles r ON r.id = m.role_id
        WHERE m.business_id = target_business_id
          AND m.user_id = public.amal_current_user_id()
          AND m.status = 'ACTIVE'
          AND r.code = ANY(allowed_role_codes)
    );
$$ LANGUAGE SQL STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;

-- Harden role/owner predicates used by RLS and explicitly scope function execution.
CREATE OR REPLACE FUNCTION public.amal_is_business_owner(target_business_id UUID) RETURNS BOOLEAN AS $$
    SELECT EXISTS (
        SELECT 1
        FROM public.businesses b
        WHERE b.id = target_business_id
          AND b.owner_user_id = public.amal_current_user_id()
    );
$$ LANGUAGE SQL STABLE SECURITY DEFINER
SET search_path = pg_catalog, public;

REVOKE ALL ON FUNCTION public.amal_user_has_role(UUID, TEXT[]) FROM PUBLIC;
REVOKE ALL ON FUNCTION public.amal_is_business_owner(UUID) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.amal_user_has_role(UUID, TEXT[]) TO amal_app_runtime;
GRANT EXECUTE ON FUNCTION public.amal_is_business_owner(UUID) TO amal_app_runtime;

-- A verified owner must be able to read the newly created business before
-- the first membership row exists. This also lets the owner predicate work
-- under FORCE RLS without requiring a BYPASSRLS function owner.
DROP POLICY IF EXISTS tenant_select_businesses ON public.businesses;
CREATE POLICY tenant_select_businesses ON public.businesses
    FOR SELECT USING (
        owner_user_id = public.amal_current_user_id()
        OR public.amal_is_active_member(id)
        OR public.amal_has_active_support_grant(id)
    );

-- Permit initial owner membership creation without requiring a membership
-- that does not exist yet. Only an owner, existing owner/org-admin, or
-- independently verified platform admin can create or change memberships.
CREATE POLICY memberships_insert_owner ON public.memberships
    FOR INSERT WITH CHECK (
        public.amal_is_business_owner(business_id)
        OR public.amal_user_has_role(business_id, ARRAY['OWNER', 'ORG_ADMIN'])
        OR public.amal_is_platform_admin()
    );

CREATE POLICY memberships_update_owner ON public.memberships
    FOR UPDATE USING (
        public.amal_is_business_owner(business_id)
        OR public.amal_user_has_role(business_id, ARRAY['OWNER', 'ORG_ADMIN'])
        OR public.amal_is_platform_admin()
    )
    WITH CHECK (
        public.amal_is_business_owner(business_id)
        OR public.amal_user_has_role(business_id, ARRAY['OWNER', 'ORG_ADMIN'])
        OR public.amal_is_platform_admin()
    );

-- Product Categories: SELECT (member or support), INSERT/UPDATE (OWNER, MANAGER, ORG_ADMIN), DELETE (OWNER, ORG_ADMIN)
CREATE POLICY categories_select ON public.product_categories
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY categories_insert ON public.product_categories
    FOR INSERT WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    );
CREATE POLICY categories_update ON public.product_categories
    FOR UPDATE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    )
    WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    );
CREATE POLICY categories_delete ON public.product_categories
    FOR DELETE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'ORG_ADMIN'])
    );

-- Products: SELECT (member or support), INSERT/UPDATE/DELETE (OWNER, MANAGER, MENU_EDITOR, ORG_ADMIN)
CREATE POLICY products_select ON public.products
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY products_insert ON public.products
    FOR INSERT WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'MENU_EDITOR', 'ORG_ADMIN'])
    );
CREATE POLICY products_update ON public.products
    FOR UPDATE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'MENU_EDITOR', 'ORG_ADMIN'])
    )
    WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'MENU_EDITOR', 'ORG_ADMIN'])
    );
CREATE POLICY products_delete ON public.products
    FOR DELETE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    );

-- Product Media: SELECT (member or support), INSERT/UPDATE/DELETE restricted to OWNER, MANAGER, ORG_ADMIN (Menu Editor excluded)
CREATE POLICY media_select ON public.product_media
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY media_insert ON public.product_media
    FOR INSERT WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    );
CREATE POLICY media_update ON public.product_media
    FOR UPDATE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    )
    WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    );
CREATE POLICY media_delete ON public.product_media
    FOR DELETE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    );

-- QR Records: SELECT (member or support), INSERT/UPDATE/DELETE restricted to OWNER, MANAGER, ORG_ADMIN
CREATE POLICY qr_select ON public.qr_records
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY qr_insert ON public.qr_records
    FOR INSERT WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    );
CREATE POLICY qr_update ON public.qr_records
    FOR UPDATE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    )
    WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    );
CREATE POLICY qr_delete ON public.qr_records
    FOR DELETE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'MANAGER', 'ORG_ADMIN'])
    );

-- Expenses: SELECT (member or support), INSERT/UPDATE/DELETE restricted to OWNER, ORG_ADMIN
CREATE POLICY expenses_select ON public.expenses
    FOR SELECT USING (
        public.amal_is_active_member(business_id)
        OR public.amal_has_active_support_grant(business_id)
    );
CREATE POLICY expenses_insert ON public.expenses
    FOR INSERT WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'ORG_ADMIN'])
        AND recorded_by_user_id = public.amal_current_user_id()
    );
CREATE POLICY expenses_update ON public.expenses
    FOR UPDATE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'ORG_ADMIN'])
    )
    WITH CHECK (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'ORG_ADMIN'])
    );
CREATE POLICY expenses_delete ON public.expenses
    FOR DELETE USING (
        public.amal_user_has_role(business_id, ARRAY['OWNER', 'ORG_ADMIN'])
    );

-- =========================================================================
-- 3. COMPOSITE UNIQUE KEYS & SAME-TENANT CONSISTENCY CONSTRAINTS
-- =========================================================================

-- Add composite unique keys on parent tables for cross-table same-tenant foreign keys
ALTER TABLE public.product_categories DROP CONSTRAINT IF EXISTS uq_product_categories_biz_id;
ALTER TABLE public.product_categories ADD CONSTRAINT uq_product_categories_biz_id UNIQUE (business_id, id);

ALTER TABLE public.products DROP CONSTRAINT IF EXISTS uq_products_biz_id;
ALTER TABLE public.products ADD CONSTRAINT uq_products_biz_id UNIQUE (business_id, id);

ALTER TABLE public.branches DROP CONSTRAINT IF EXISTS uq_branches_biz_id;
ALTER TABLE public.branches ADD CONSTRAINT uq_branches_biz_id UNIQUE (business_id, id);

ALTER TABLE public.suppliers DROP CONSTRAINT IF EXISTS uq_suppliers_biz_id;
ALTER TABLE public.suppliers ADD CONSTRAINT uq_suppliers_biz_id UNIQUE (business_id, id);

-- Add composite foreign keys enforcing same-tenant consistency.
-- Fail closed before DDL if pre-existing orphan/cross-tenant references exist.
-- Never delete or silently rewrite tenant records to make constraints pass.
DO $$
DECLARE
    v_products BIGINT;
    v_media BIGINT;
    v_departments BIGINT;
    v_purchase_orders BIGINT;
    v_employees BIGINT;
    v_qr_records BIGINT;
BEGIN
    SELECT count(*) INTO v_products
    FROM public.products p
    WHERE p.category_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.product_categories c
          WHERE c.business_id = p.business_id AND c.id = p.category_id
      );

    SELECT count(*) INTO v_media
    FROM public.product_media m
    WHERE m.product_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.products p
          WHERE p.business_id = m.business_id AND p.id = m.product_id
      );

    SELECT count(*) INTO v_departments
    FROM public.departments d
    WHERE d.branch_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.branches b
          WHERE b.business_id = d.business_id AND b.id = d.branch_id
      );

    SELECT count(*) INTO v_purchase_orders
    FROM public.purchase_orders po
    WHERE po.supplier_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.suppliers s
          WHERE s.business_id = po.business_id AND s.id = po.supplier_id
      );

    SELECT count(*) INTO v_employees
    FROM public.employees e
    WHERE e.branch_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.branches b
          WHERE b.business_id = e.business_id AND b.id = e.branch_id
      );

    SELECT count(*) INTO v_qr_records
    FROM public.qr_records qr
    WHERE qr.branch_id IS NOT NULL
      AND NOT EXISTS (
          SELECT 1 FROM public.branches b
          WHERE b.business_id = qr.business_id AND b.id = qr.branch_id
      );

    IF v_products + v_media + v_departments + v_purchase_orders + v_employees + v_qr_records > 0 THEN
        RAISE EXCEPTION
            'AMAL tenant-integrity precheck failed: products=%, product_media=%, departments=%, purchase_orders=%, employees=%, qr_records=%',
            v_products, v_media, v_departments, v_purchase_orders, v_employees, v_qr_records
            USING HINT = 'Run a reviewed read-only inconsistency report, back up the database, and approve any row-level repair separately before retrying this migration.';
    END IF;
END
$$;

ALTER TABLE public.products DROP CONSTRAINT IF EXISTS fk_products_category_tenant;
ALTER TABLE public.products ADD CONSTRAINT fk_products_category_tenant
    FOREIGN KEY (business_id, category_id) REFERENCES public.product_categories (business_id, id)
    ON DELETE RESTRICT;

ALTER TABLE public.product_media DROP CONSTRAINT IF EXISTS fk_media_product_tenant;
ALTER TABLE public.product_media ADD CONSTRAINT fk_media_product_tenant
    FOREIGN KEY (business_id, product_id) REFERENCES public.products (business_id, id)
    ON DELETE CASCADE;

ALTER TABLE public.departments DROP CONSTRAINT IF EXISTS fk_departments_branch_tenant;
ALTER TABLE public.departments ADD CONSTRAINT fk_departments_branch_tenant
    FOREIGN KEY (business_id, branch_id) REFERENCES public.branches (business_id, id)
    ON DELETE CASCADE;

ALTER TABLE public.purchase_orders DROP CONSTRAINT IF EXISTS fk_po_supplier_tenant;
ALTER TABLE public.purchase_orders ADD CONSTRAINT fk_po_supplier_tenant
    FOREIGN KEY (business_id, supplier_id) REFERENCES public.suppliers (business_id, id)
    ON DELETE RESTRICT;

ALTER TABLE public.employees DROP CONSTRAINT IF EXISTS fk_employees_branch_tenant;
ALTER TABLE public.employees ADD CONSTRAINT fk_employees_branch_tenant
    FOREIGN KEY (business_id, branch_id) REFERENCES public.branches (business_id, id)
    ON DELETE SET NULL (branch_id);

ALTER TABLE public.qr_records DROP CONSTRAINT IF EXISTS fk_qr_branch_tenant;
ALTER TABLE public.qr_records ADD CONSTRAINT fk_qr_branch_tenant
    FOREIGN KEY (business_id, branch_id) REFERENCES public.branches (business_id, id)
    ON DELETE CASCADE;

-- =========================================================================
-- 4. SESSION, PASSWORD RESET, AND AUDIT RLS REINFORCEMENT
-- =========================================================================
DROP POLICY IF EXISTS auth_sessions_self ON public.auth_sessions;
DROP POLICY IF EXISTS auth_sessions_self_modify ON public.auth_sessions;

CREATE POLICY auth_sessions_owner ON public.auth_sessions
    FOR SELECT USING (user_id = public.amal_current_user_id() OR public.amal_is_platform_admin());

CREATE POLICY auth_sessions_owner_modify ON public.auth_sessions
    FOR ALL USING (user_id = public.amal_current_user_id())
    WITH CHECK (user_id = public.amal_current_user_id());

DROP POLICY IF EXISTS password_reset_self ON public.password_reset_tokens;
CREATE POLICY password_reset_owner ON public.password_reset_tokens
    FOR ALL USING (user_id = public.amal_current_user_id())
    WITH CHECK (user_id = public.amal_current_user_id());
