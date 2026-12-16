-- AMAL disposable PostgreSQL security smoke test.
-- Run only against an ephemeral CI database after applying migrations 001-010.
BEGIN;

INSERT INTO public.users (id, email, full_name)
VALUES
  ('10000000-0000-4000-8000-000000000001', 'tenant-a@example.test', 'Tenant A'),
  ('10000000-0000-4000-8000-000000000002', 'tenant-b@example.test', 'Tenant B'),
  ('10000000-0000-4000-8000-000000000003', 'tenant-a-staff@example.test', 'Tenant A Staff');

INSERT INTO public.users (id, email, full_name, is_platform_admin)
VALUES
  ('10000000-0000-4000-8000-000000000005', 'platform-admin@example.test', 'Platform Admin', TRUE),
  ('10000000-0000-4000-8000-000000000006', 'support-agent@example.test', 'Support Agent', FALSE),
  ('10000000-0000-4000-8000-000000000007', 'expired-support@example.test', 'Expired Support', FALSE);

INSERT INTO public.businesses
  (id, owner_user_id, category_id, slug, name, address, phone)
VALUES
  ('20000000-0000-4000-8000-000000000001',
   '10000000-0000-4000-8000-000000000001',
   (SELECT id FROM public.business_categories WHERE code = 'RESTAURANT'),
   'tenant-a-smoke', 'Tenant A Business', 'Jimma', '+251900000001'),
  ('20000000-0000-4000-8000-000000000002',
   '10000000-0000-4000-8000-000000000002',
   (SELECT id FROM public.business_categories WHERE code = 'RESTAURANT'),
   'tenant-b-smoke', 'Tenant B Business', 'Jimma', '+251900000002');

INSERT INTO public.businesses
  (id, owner_user_id, category_id, slug, name, address, phone, is_published)
VALUES
  ('20000000-0000-4000-8000-000000000004',
   '10000000-0000-4000-8000-000000000001',
   (SELECT id FROM public.business_categories WHERE code = 'RESTAURANT'),
   'support-private-a', 'Support Private A', 'Jimma', '+251900000004', FALSE),
  ('20000000-0000-4000-8000-000000000005',
   '10000000-0000-4000-8000-000000000002',
   (SELECT id FROM public.business_categories WHERE code = 'RESTAURANT'),
   'support-private-b', 'Support Private B', 'Jimma', '+251900000005', FALSE);

INSERT INTO public.support_requests
  (id, business_id, requester_user_id, approver_user_id, reason, duration_minutes, status, approved_at, expires_at)
VALUES
  ('60000000-0000-4000-8000-000000000001',
   '20000000-0000-4000-8000-000000000004',
   '10000000-0000-4000-8000-000000000006',
   NULL, 'CI dual-approval test', 30, 'PENDING_APPROVAL', NULL, NULL),
  ('60000000-0000-4000-8000-000000000002',
   '20000000-0000-4000-8000-000000000004',
   '10000000-0000-4000-8000-000000000007',
   '10000000-0000-4000-8000-000000000005',
   'CI expired-grant test', 30, 'ACTIVE', now() - interval '2 hours', now() - interval '1 hour'),
  ('60000000-0000-4000-8000-000000000003',
   '20000000-0000-4000-8000-000000000001',
   '10000000-0000-4000-8000-000000000005',
   NULL, 'CI admin self-approval denial test', 30, 'PENDING_APPROVAL', NULL, NULL);

INSERT INTO public.product_categories (id, business_id, name_en)
VALUES
  ('30000000-0000-4000-8000-000000000001',
   '20000000-0000-4000-8000-000000000001', 'Tenant A Menu'),
  ('30000000-0000-4000-8000-000000000002',
   '20000000-0000-4000-8000-000000000002', 'Tenant B Menu');

INSERT INTO public.product_categories (id, business_id, name_en)
VALUES
  ('30000000-0000-4000-8000-000000000003',
   '20000000-0000-4000-8000-000000000004', 'Support Private A Menu'),
  ('30000000-0000-4000-8000-000000000004',
   '20000000-0000-4000-8000-000000000005', 'Support Private B Menu');

INSERT INTO public.products
  (id, business_id, category_id, name_en, price_etb_cents)
VALUES
  ('40000000-0000-4000-8000-000000000001',
   '20000000-0000-4000-8000-000000000001',
   '30000000-0000-4000-8000-000000000001', 'Tenant A Product', 12500),
  ('40000000-0000-4000-8000-000000000002',
   '20000000-0000-4000-8000-000000000002',
   '30000000-0000-4000-8000-000000000002', 'Tenant B Product', 15000);

INSERT INTO public.products
  (id, business_id, category_id, name_en, price_etb_cents)
VALUES
  ('40000000-0000-4000-8000-000000000003',
   '20000000-0000-4000-8000-000000000004',
   '30000000-0000-4000-8000-000000000003', 'Support Private A Product', 12500),
  ('40000000-0000-4000-8000-000000000004',
   '20000000-0000-4000-8000-000000000005',
   '30000000-0000-4000-8000-000000000004', 'Support Private B Product', 15000);

INSERT INTO public.product_media
  (business_id, product_id, media_type, storage_key, cdn_url, mime_type, file_size_bytes, is_primary)
VALUES
  ('20000000-0000-4000-8000-000000000001',
   '40000000-0000-4000-8000-000000000001',
   'MAIN_IMAGE', 'tenant-a/main.jpg', 'https://cdn.example.test/a.jpg', 'image/jpeg', 1024, TRUE),
  ('20000000-0000-4000-8000-000000000002',
   '40000000-0000-4000-8000-000000000002',
   'MAIN_IMAGE', 'tenant-b/main.jpg', 'https://cdn.example.test/b.jpg', 'image/jpeg', 1024, TRUE);

INSERT INTO public.password_reset_tokens (user_id, token_hash, expires_at)
VALUES ('10000000-0000-4000-8000-000000000001', 'smoke-reset-token-hash', now() + interval '1 hour');

INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
VALUES (
  '50000000-0000-4000-8000-000000000002',
  '10000000-0000-4000-8000-000000000002',
  'tenant-b-session-hash',
  now() + interval '1 hour',
  '127.0.0.2'
);

INSERT INTO public.memberships (user_id, business_id, role_id, status)
SELECT '10000000-0000-4000-8000-000000000002',
       '20000000-0000-4000-8000-000000000002', id, 'ACTIVE'
FROM public.roles WHERE code = 'OWNER';

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_catalog.pg_roles
    WHERE rolname = 'amal_app_runtime'
      AND NOT rolsuper AND NOT rolbypassrls AND NOT rolcreaterole AND NOT rolcreatedb
  ) THEN
    RAISE EXCEPTION 'Runtime role has unsafe PostgreSQL role attributes';
  END IF;

  IF has_column_privilege('amal_app_runtime', 'public.users', 'is_platform_admin', 'UPDATE') THEN
    RAISE EXCEPTION 'Runtime role must not update users.is_platform_admin';
  END IF;

  IF NOT has_column_privilege('amal_app_runtime', 'public.users', 'password_hash', 'UPDATE') THEN
    RAISE EXCEPTION 'Runtime role must be able to update password_hash for password reset';
  END IF;

  IF EXISTS (
    SELECT 1
    FROM pg_catalog.pg_roles AS elevated_role
    WHERE (
      elevated_role.rolsuper
      OR elevated_role.rolbypassrls
      OR elevated_role.rolcreatedb
      OR elevated_role.rolcreaterole
      OR elevated_role.rolreplication
    )
    AND pg_catalog.pg_has_role('amal_app_runtime', elevated_role.oid, 'MEMBER')
  ) THEN
    RAISE EXCEPTION 'Runtime role must not inherit membership in any elevated PostgreSQL role';
  END IF;

  IF has_table_privilege('amal_app_runtime', 'public.users', 'INSERT')
     OR has_table_privilege('amal_app_runtime', 'public.users', 'UPDATE')
     OR has_table_privilege('amal_app_runtime', 'public.auth_sessions', 'INSERT')
     OR has_table_privilege('amal_app_runtime', 'public.auth_sessions', 'UPDATE')
     OR has_table_privilege('amal_app_runtime', 'public.password_reset_tokens', 'INSERT')
     OR has_table_privilege('amal_app_runtime', 'public.password_reset_tokens', 'UPDATE') THEN
    RAISE EXCEPTION 'Account/session/reset tables must use column-scoped DML grants only';
  END IF;

  IF has_column_privilege('amal_app_runtime', 'public.users', 'email_verified_at', 'UPDATE') THEN
    RAISE EXCEPTION 'Runtime role must not rewrite existing email verification state';
  END IF;

  IF has_column_privilege('amal_app_runtime', 'public.auth_sessions', 'token_hash', 'UPDATE')
     OR has_column_privilege('amal_app_runtime', 'public.auth_sessions', 'refresh_token_hash', 'UPDATE')
     OR has_column_privilege('amal_app_runtime', 'public.auth_sessions', 'expires_at', 'UPDATE') THEN
    RAISE EXCEPTION 'Runtime role must not rewrite session credentials or extend session expiry';
  END IF;

  IF NOT has_column_privilege('amal_app_runtime', 'public.auth_sessions', 'revoked_at', 'UPDATE') THEN
    RAISE EXCEPTION 'Runtime role must retain permission to revoke its own sessions';
  END IF;

  IF NOT has_column_privilege('amal_app_runtime', 'public.password_reset_tokens', 'used_at', 'UPDATE') THEN
    RAISE EXCEPTION 'Runtime role must retain permission to consume password-reset tokens';
  END IF;

  IF has_table_privilege('amal_app_runtime', 'public.users', 'DELETE') THEN
    RAISE EXCEPTION 'Runtime role must not delete user accounts';
  END IF;

  IF has_table_privilege('amal_app_runtime', 'public.auth_sessions', 'DELETE')
     OR has_table_privilege('amal_app_runtime', 'public.password_reset_tokens', 'DELETE') THEN
    RAISE EXCEPTION 'Runtime role must not directly delete sessions or password-reset tokens';
  END IF;

  IF has_column_privilege('amal_app_runtime', 'public.users', 'deleted_at', 'UPDATE') THEN
    RAISE EXCEPTION 'Runtime role must not directly change the account deletion marker';
  END IF;

  IF has_function_privilege('amal_app_runtime', 'public.amal_detect_inconsistent_records()', 'EXECUTE') THEN
    RAISE EXCEPTION 'Runtime role must not execute privileged diagnostics';
  END IF;

  IF NOT has_function_privilege('amal_app_runtime', 'public.amal_user_has_role(uuid,text[])', 'EXECUTE') THEN
    RAISE EXCEPTION 'Runtime role is missing the RLS role-check helper grant';
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_catalog.pg_class c
    WHERE c.oid = 'public.businesses'::regclass
      AND c.relrowsecurity AND c.relforcerowsecurity
  ) THEN
    RAISE EXCEPTION 'Businesses must have ENABLE and FORCE ROW LEVEL SECURITY';
  END IF;
END
$$;

SET LOCAL ROLE amal_app_runtime;
SELECT pg_catalog.set_config('app.current_user_id', '', true);
SELECT pg_catalog.set_config('app.current_business_id', '', true);

DO $$
DECLARE
  v_businesses BIGINT;
  v_base_businesses BIGINT;
  v_private_view_columns BIGINT;
  v_categories BIGINT;
  v_products BIGINT;
  v_media BIGINT;
  v_auth_lookup BIGINT;
  v_reset_lookup BIGINT;
BEGIN
  SELECT count(*) INTO v_businesses
  FROM public.public_storefronts
  WHERE business_id IN (
    '20000000-0000-4000-8000-000000000001',
    '20000000-0000-4000-8000-000000000002'
  );

  SELECT count(*) INTO v_base_businesses
  FROM public.businesses
  WHERE id IN (
    '20000000-0000-4000-8000-000000000001',
    '20000000-0000-4000-8000-000000000002'
  );

  SELECT count(*) INTO v_private_view_columns
  FROM information_schema.columns
  WHERE table_schema = 'public'
    AND table_name = 'public_storefronts'
    AND column_name IN ('owner_user_id', 'qr_scans7d', 'views_last_7_days', 'subscription_plan');
  SELECT count(*) INTO v_categories
  FROM public.product_categories
  WHERE id IN (
    '30000000-0000-4000-8000-000000000001',
    '30000000-0000-4000-8000-000000000002'
  );
  SELECT count(*) INTO v_products
  FROM public.products
  WHERE id IN (
    '40000000-0000-4000-8000-000000000001',
    '40000000-0000-4000-8000-000000000002'
  );
  SELECT count(*) INTO v_media
  FROM public.product_media
  WHERE product_id IN (
    '40000000-0000-4000-8000-000000000001',
    '40000000-0000-4000-8000-000000000002'
  );

  IF v_businesses <> 2 OR v_base_businesses <> 0 OR v_private_view_columns <> 0
     OR v_categories <> 2 OR v_products <> 2 OR v_media <> 2 THEN
    RAISE EXCEPTION 'Public menu projection/RLS mismatch: storefronts %, base businesses %, private view columns %, categories %, products %, media %',
      v_businesses, v_base_businesses, v_private_view_columns, v_categories, v_products, v_media;
  END IF;

  SELECT count(*) INTO v_auth_lookup
  FROM public.amal_auth_lookup_user_by_email('tenant-a@example.test');
  IF v_auth_lookup <> 1 THEN
    RAISE EXCEPTION 'Narrow authentication lookup function did not find exact email';
  END IF;

  SELECT count(*) INTO v_reset_lookup
  FROM public.amal_auth_lookup_password_reset('smoke-reset-token-hash');
  IF v_reset_lookup <> 1 THEN
    RAISE EXCEPTION 'Narrow password-reset lookup function did not find valid token';
  END IF;

  -- Self-registration may insert only the server-generated ID matching GUC.
  PERFORM pg_catalog.set_config('app.current_user_id', '10000000-0000-4000-8000-000000000004', true);
  INSERT INTO public.users (id, email, full_name)
  VALUES ('10000000-0000-4000-8000-000000000004', 'new-user@example.test', 'New User');
  PERFORM pg_catalog.set_config('app.current_user_id', '', true);
END
$$;

SELECT pg_catalog.set_config('app.current_user_id', '10000000-0000-4000-8000-000000000001', true);

DO $$
DECLARE
  v_visible_businesses BIGINT;
  v_affected BIGINT;
  v_visible_categories BIGINT;
  v_support_businesses BIGINT;
  v_support_products BIGINT;
BEGIN
  SELECT count(*) INTO v_visible_businesses
  FROM public.businesses
  WHERE id IN (
    '20000000-0000-4000-8000-000000000001',
    '20000000-0000-4000-8000-000000000002'
  );

  IF v_visible_businesses <> 1 THEN
    RAISE EXCEPTION 'Tenant A must see exactly its own business before membership bootstrap; saw %', v_visible_businesses;
  END IF;

  -- The owner can create the first membership without an existing membership.
  INSERT INTO public.memberships (user_id, business_id, role_id, status)
  SELECT '10000000-0000-4000-8000-000000000001',
         '20000000-0000-4000-8000-000000000001', id, 'ACTIVE'
  FROM public.roles WHERE code = 'OWNER';

  -- Session issuance/revocation and password-reset consumption remain user-scoped.
  INSERT INTO public.auth_sessions (id, user_id, token_hash, expires_at, source_ip)
  VALUES (
    '50000000-0000-4000-8000-000000000001',
    '10000000-0000-4000-8000-000000000001',
    'tenant-a-session-hash',
    now() + interval '1 hour',
    '127.0.0.1'
  );

  UPDATE public.auth_sessions
  SET revoked_at = now()
  WHERE id = '50000000-0000-4000-8000-000000000002';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 0 THEN
    RAISE EXCEPTION 'Tenant A revoked Tenant B session';
  END IF;

  UPDATE public.auth_sessions
  SET revoked_at = now()
  WHERE id = '50000000-0000-4000-8000-000000000001'
    AND user_id = '10000000-0000-4000-8000-000000000001';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 1 THEN
    RAISE EXCEPTION 'Tenant A could not revoke its own session';
  END IF;

  INSERT INTO public.password_reset_tokens (user_id, token_hash, expires_at)
  VALUES ('10000000-0000-4000-8000-000000000001', 'runtime-reset-token-hash', now() + interval '1 hour');

  UPDATE public.password_reset_tokens
  SET used_at = now()
  WHERE user_id = '10000000-0000-4000-8000-000000000001'
    AND token_hash = 'runtime-reset-token-hash'
    AND used_at IS NULL
    AND expires_at > now();
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 1 THEN
    RAISE EXCEPTION 'Tenant A could not consume its own password-reset token';
  END IF;

  IF EXISTS (
    SELECT 1 FROM public.amal_auth_lookup_password_reset('runtime-reset-token-hash')
  ) THEN
    RAISE EXCEPTION 'Consumed password-reset token remained valid';
  END IF;

  UPDATE public.users
  SET password_hash = 'smoke-test-updated-hash', updated_at = now()
  WHERE id = '10000000-0000-4000-8000-000000000001';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 1 THEN
    RAISE EXCEPTION 'Tenant A could not update its own password hash';
  END IF;

  -- Audit inserts must bind both the actor and any tenant to the RLS identity.
  INSERT INTO public.audit_logs (actor_user_id, actor_email, business_id, action, target)
  VALUES (
    '10000000-0000-4000-8000-000000000001',
    'tenant-a@example.test',
    '20000000-0000-4000-8000-000000000001',
    'SMOKE_TEST',
    'tenant-a'
  );

  BEGIN
    INSERT INTO public.audit_logs (actor_user_id, actor_email, business_id, action, target)
    VALUES (
      '10000000-0000-4000-8000-000000000001',
      'tenant-a@example.test',
      '20000000-0000-4000-8000-000000000002',
      'SMOKE_TEST',
      'tenant-b'
    );
    RAISE EXCEPTION 'Tenant A wrote an audit event for Tenant B';
  EXCEPTION
    WHEN insufficient_privilege THEN
      NULL;
  END;

  BEGIN
    INSERT INTO public.audit_logs (actor_user_id, actor_email, business_id, action, target)
    VALUES (
      '10000000-0000-4000-8000-000000000001',
      'forged-email@example.test',
      '20000000-0000-4000-8000-000000000001',
      'SMOKE_TEST',
      'forged_actor_email'
    );
    RAISE EXCEPTION 'Tenant A forged the actor email in an audit event';
  EXCEPTION
    WHEN insufficient_privilege THEN
      NULL;
  END;

  SELECT count(*) INTO v_visible_categories
  FROM public.product_categories
  WHERE id IN (
    '30000000-0000-4000-8000-000000000001',
    '30000000-0000-4000-8000-000000000002'
  );

  -- Published menu categories are intentionally public; writes remain tenant-scoped.
  IF v_visible_categories <> 2 THEN
    RAISE EXCEPTION 'Tenant A should read both published public menu categories; saw %', v_visible_categories;
  END IF;

  UPDATE public.product_categories
  SET name_en = 'CROSS_TENANT_WRITE_SHOULD_FAIL'
  WHERE id = '30000000-0000-4000-8000-000000000002';
  GET DIAGNOSTICS v_affected = ROW_COUNT;

  IF v_affected <> 0 THEN
    RAISE EXCEPTION 'Tenant A modified Tenant B menu category';
  END IF;

  UPDATE public.businesses
  SET name = 'CROSS_TENANT_WRITE_SHOULD_FAIL'
  WHERE id = '20000000-0000-4000-8000-000000000002';
  GET DIAGNOSTICS v_affected = ROW_COUNT;

  IF v_affected <> 0 THEN
    RAISE EXCEPTION 'Tenant A modified Tenant B business';
  END IF;

  INSERT INTO public.memberships (user_id, business_id, role_id, status)
  SELECT '10000000-0000-4000-8000-000000000003',
         '20000000-0000-4000-8000-000000000001', id, 'ACTIVE'
  FROM public.roles WHERE code = 'MENU_EDITOR';

  -- Tenant A must not create a membership in Tenant B.
  BEGIN
    INSERT INTO public.memberships (user_id, business_id, role_id, status)
    SELECT '10000000-0000-4000-8000-000000000003',
           '20000000-0000-4000-8000-000000000002', id, 'ACTIVE'
    FROM public.roles WHERE code = 'MENU_EDITOR';
    RAISE EXCEPTION 'Tenant A created a membership in Tenant B';
  EXCEPTION
    WHEN insufficient_privilege THEN
      NULL;
  END;
  -- Real runtime registration: self-insert, business creation and initial OWNER membership.
  PERFORM pg_catalog.set_config('app.current_user_id', '10000000-0000-4000-8000-000000000008', true);
  INSERT INTO public.users (id, email, password_hash, full_name, auth_provider)
  VALUES (
    '10000000-0000-4000-8000-000000000008',
    'new-owner@example.test',
    'smoke-password-hash',
    'New Owner',
    'EMAIL'
  );

  INSERT INTO public.businesses
    (id, owner_user_id, category_id, slug, name, city, address, phone, is_published)
  SELECT
    '20000000-0000-4000-8000-000000000003',
    '10000000-0000-4000-8000-000000000008',
    id,
    'new-owner-smoke',
    'New Owner Business',
    'Jimma',
    'Jimma, Oromia',
    '+251911000004',
    FALSE
  FROM public.business_categories
  WHERE code = 'RESTAURANT';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 1 THEN
    RAISE EXCEPTION 'New owner could not create their first business';
  END IF;

  INSERT INTO public.memberships (user_id, business_id, role_id, status)
  SELECT
    '10000000-0000-4000-8000-000000000008',
    '20000000-0000-4000-8000-000000000003',
    id,
    'ACTIVE'
  FROM public.roles
  WHERE code = 'OWNER' AND scope_type = 'BUSINESS';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 1 THEN
    RAISE EXCEPTION 'New business owner could not create initial OWNER membership';
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM public.businesses
    WHERE id = '20000000-0000-4000-8000-000000000003'
      AND owner_user_id = '10000000-0000-4000-8000-000000000008'
      AND is_published = FALSE
  ) THEN
    RAISE EXCEPTION 'New business owner cannot read their unpublished business';
  END IF;

  IF EXISTS (
    SELECT 1 FROM public.public_storefronts
    WHERE business_id = '20000000-0000-4000-8000-000000000003'
  ) THEN
    RAISE EXCEPTION 'Unpublished business leaked into public storefront view';
  END IF;

  -- The new owner can create categories/products, publish, and create a canonical QR record.
  INSERT INTO public.product_categories (id, business_id, name_en, name_am, name_om)
  VALUES (
    '30000000-0000-4000-8000-000000000005',
    '20000000-0000-4000-8000-000000000003',
    'First Menu',
    'የመጀመሪያ ምናሌ',
    'Menuu Jalqabaa'
  );

  INSERT INTO public.products
    (id, business_id, category_id, name_en, price_etb_cents, dietary_tag)
  VALUES (
    '40000000-0000-4000-8000-000000000005',
    '20000000-0000-4000-8000-000000000003',
    '30000000-0000-4000-8000-000000000005',
    'Ethiopian Coffee',
    25000,
    'FASTING'
  );

  UPDATE public.businesses
  SET is_published = TRUE, updated_at = now()
  WHERE id = '20000000-0000-4000-8000-000000000003';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 1 THEN
    RAISE EXCEPTION 'Business owner could not publish a completed digital menu';
  END IF;

  INSERT INTO public.qr_records (business_id, public_url, label, template_style)
  VALUES (
    '20000000-0000-4000-8000-000000000003',
    'https://amal.et/m/new-owner-smoke',
    'Main Menu QR',
    'A4_POSTER'
  );

  IF NOT EXISTS (
    SELECT 1 FROM public.public_storefronts
    WHERE business_id = '20000000-0000-4000-8000-000000000003'
      AND slug = 'new-owner-smoke'
  ) THEN
    RAISE EXCEPTION 'Published business is not visible through the public storefront projection';
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM public.products
    WHERE id = '40000000-0000-4000-8000-000000000005'
      AND business_id = '20000000-0000-4000-8000-000000000003'
  ) THEN
    RAISE EXCEPTION 'Business owner cannot read the product they created';
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM public.qr_records
    WHERE business_id = '20000000-0000-4000-8000-000000000003'
      AND public_url = 'https://amal.et/m/new-owner-smoke'
  ) THEN
    RAISE EXCEPTION 'Business owner could not create the canonical menu QR payload';
  END IF;

  BEGIN
    INSERT INTO public.qr_records
      (business_id, public_url, label, template_style)
    VALUES (
      '20000000-0000-4000-8000-000000000003',
      'https://amal.et/m/new-owner-smoke',
      'Duplicate Main QR',
      'A4_POSTER'
    );
    RAISE EXCEPTION 'A business created more than one primary QR record';
  EXCEPTION
    WHEN unique_violation THEN
      NULL;
  END;

  -- A support agent cannot approve their own request.
  PERFORM pg_catalog.set_config('app.current_user_id', '10000000-0000-4000-8000-000000000006', true);
  UPDATE public.support_requests
  SET approver_user_id = '10000000-0000-4000-8000-000000000006',
      status = 'ACTIVE',
      approved_at = now(),
      expires_at = now() + interval '30 minutes'
  WHERE id = '60000000-0000-4000-8000-000000000001';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 0 THEN
    RAISE EXCEPTION 'Support requester self-approved their own support grant';
  END IF;

  -- A platform admin cannot approve their own support request either.
  PERFORM pg_catalog.set_config('app.current_user_id', '10000000-0000-4000-8000-000000000005', true);
  UPDATE public.support_requests
  SET approver_user_id = '10000000-0000-4000-8000-000000000005',
      status = 'ACTIVE',
      approved_at = now(),
      expires_at = now() + interval '30 minutes'
  WHERE id = '60000000-0000-4000-8000-000000000003';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 0 THEN
    RAISE EXCEPTION 'Platform admin self-approved their own support grant';
  END IF;

  -- A different platform admin may approve the support agent's request.
  UPDATE public.support_requests
  SET approver_user_id = '10000000-0000-4000-8000-000000000005',
      status = 'ACTIVE',
      approved_at = now(),
      expires_at = now() + interval '30 minutes'
  WHERE id = '60000000-0000-4000-8000-000000000001';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 1 THEN
    RAISE EXCEPTION 'Independent platform admin could not approve support request';
  END IF;

  -- The approved support agent can read only the granted business and its menu.
  PERFORM pg_catalog.set_config('app.current_user_id', '10000000-0000-4000-8000-000000000006', true);
  SELECT count(*) INTO v_support_businesses
  FROM public.businesses
  WHERE id IN (
    '20000000-0000-4000-8000-000000000004',
    '20000000-0000-4000-8000-000000000005'
  );
  IF v_support_businesses <> 1 THEN
    RAISE EXCEPTION 'Support agent must read exactly the granted business; saw %', v_support_businesses;
  END IF;

  SELECT count(*) INTO v_support_products
  FROM public.products
  WHERE id IN (
    '40000000-0000-4000-8000-000000000003',
    '40000000-0000-4000-8000-000000000004'
  );
  IF v_support_products <> 1 THEN
    RAISE EXCEPTION 'Support agent must read only the granted business menu; saw %', v_support_products;
  END IF;

  UPDATE public.products
  SET name_en = 'SUPPORT_WRITE_MUST_FAIL'
  WHERE id = '40000000-0000-4000-8000-000000000003';
  GET DIAGNOSTICS v_affected = ROW_COUNT;
  IF v_affected <> 0 THEN
    RAISE EXCEPTION 'Read-only support agent modified tenant product';
  END IF;

  -- An expired support grant must not expose the business.
  PERFORM pg_catalog.set_config('app.current_user_id', '10000000-0000-4000-8000-000000000007', true);
  SELECT count(*) INTO v_support_businesses
  FROM public.businesses
  WHERE id = '20000000-0000-4000-8000-000000000004';
  IF v_support_businesses <> 0 THEN
    RAISE EXCEPTION 'Expired support grant still exposes tenant business';
  END IF;
END
$$;

ROLLBACK;
