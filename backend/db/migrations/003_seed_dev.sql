-- AMAL 2027 — Isolated Development Seed Data (Migration 003)
-- Strictly flagged is_demo = TRUE so production queries filter out fictional Jimma demo tenants.

INSERT INTO business_categories (code, name_en, name_am, name_om, supports_hotel_ops, sort_order) VALUES
    ('COFFEE_HOUSE', 'Coffee Houses', 'ቡና ቤቶች', 'Manneen Buna', FALSE, 1),
    ('RESTAURANT', 'Restaurants', 'ምግብ ቤቶች', 'Manneen Nyaataa', FALSE, 2),
    ('HOTEL', 'Hotels', 'ሆቴሎች', 'Hoteelota', TRUE, 3),
    ('JUICE_SHOP', 'Juice Shops', 'ጁስ ቤቶች', 'Manneen Cuunfaa', FALSE, 4),
    ('FAST_FOOD', 'Fast Food', 'ፈጣን ምግብ', 'Nyaata Ariifachiisaa', FALSE, 5),
    ('BAKERY', 'Bakeries', 'ዳቦ ቤቶች', 'Manneen Daabboo', FALSE, 6),
    ('TRADITIONAL_ETHIOPIAN', 'Traditional Ethiopian', 'ባህላዊ ምግብ', 'Nyaata Aadaa', FALSE, 7);

INSERT INTO roles (code, scope_type, description) VALUES
    ('OWNER', 'BUSINESS', 'Full tenant ownership, billing, staff, and catalog control'),
    ('MANAGER', 'BUSINESS', 'Catalog, QR stats, and staff operations without billing deletion'),
    ('MENU_EDITOR', 'BUSINESS', 'Catalog availability and item editing only'),
    ('ORG_ADMIN', 'ORGANIZATION', 'Multi-business and branch oversight'),
    ('PLATFORM_ADMIN', 'PLATFORM', 'Metadata-only tenant governance and manual receipt review');

INSERT INTO entitlement_configs (plan_code, display_name, max_products, max_branches, max_video_uploads, custom_qr_branding, orders_module_enabled, hotel_module_enabled, monthly_price_etb_cents) VALUES
    ('STANDARD', 'STANDARD', 30, 1, 0, FALSE, FALSE, FALSE, 0),
    ('PREMIUM', 'PREMIUM', 150, 1, 15, TRUE, TRUE, FALSE, NULL),
    ('PREMIUM_PLUS', 'PREMIUM++', 1000, 10, 100, TRUE, TRUE, TRUE, NULL);
