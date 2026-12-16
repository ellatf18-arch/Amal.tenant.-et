# AMAL Product Strategy & Competitive Benchmark (2027)

**Status:** Product direction and staged roadmap  
**Market entry:** Jimma, Oromia, Ethiopia  
**Product principle:** One connected hospitality platform; launch a narrow, reliable revenue product first.

## 1. Product vision

AMAL is a multi-tenant hospitality and local-commerce platform connecting public business discovery, digital menus, ordering, business operations, and customer relationships. It should serve restaurants, cafés, hotels, juice shops, bakeries, fast food, and other hospitality operators.

AMAL must not become a collection of unrelated mini-apps. Shared business, catalog, order, customer, staff, and reporting foundations should power each module.

## 2. Competitive lessons

This is a feature-pattern benchmark, not a claim that AMAL should copy another company's product or interface.

| Reference category | Patterns worth learning from | AMAL adaptation |
|---|---|---|
| TikTok / Reels / Shorts | Vertical short video, fast discovery, creator/business storytelling | Optional local food and hospitality discovery clips; business-owned posts; transparent ranking; no requirement to build a full social network at launch |
| Instagram | Visual business profiles, stories, product highlights, direct contact, shareable posts | Rich business storefronts, menu highlights, offers, gallery, share-to-social links |
| Facebook | Local pages, community groups, events, reviews, messaging | Verified business pages, local offers/events, moderated reviews, community discovery |
| Delivery marketplaces | Restaurant discovery, item availability, delivery zones, order status, customer support | Later marketplace with pickup/delivery choice, clear fees, merchant-controlled availability and order status |
| QR/digital menu tools | Fast mobile loading, clear categories, editable items/prices, QR lifecycle, multiple languages | Lightweight mobile menu at `amal.et/m/<slug>`, downloadable print-ready QR, multilingual menu and central catalog |
| Restaurant POS/billing systems | Fast checkout, table/order handling, kitchen tickets, split bills, stock deduction, shift close, reports | Modular POS and operations suite after the menu foundation; role permissions and auditable cash/shift reconciliation |

Research reviewed includes current 2026 digital-menu, restaurant marketing, connected restaurant technology, POS feature, and management-software guidance. Important themes: mobile-first menus, accurate item/price data, one source of truth, clear customer actions, POS/order-channel integration, and measurable repeat visits. Sources are linked in the release research notes or project brief.

## 3. Product surfaces and access model

### Public experience — no account required to browse
- AMAL home and local discovery.
- Search and category browse for public/verified businesses.
- Public business profile, operating details, photos, offers and public posts.
- Public digital menu and QR landing pages.
- Public reviews/ratings only after moderation and anti-abuse controls.
- Shareable links and social previews.
- Later: public ordering, pickup/delivery availability, order tracking and loyalty entry points.

Public means publicly viewable information. It does **not** mean private business data, POS transactions, customer identities, staff records, analytics, or admin tools are exposed.

### Private, subscription-controlled business workspace
- Owner/manager dashboard and business profile management.
- Menu, categories, variants, add-ons, availability and QR assets.
- Staff accounts, role-based access, audit trail and approvals.
- Posts, campaigns, offers and review responses.
- Orders, tables, POS/billing, kitchen display and receipts when enabled.
- Inventory, ingredients, purchasing and waste tracking in later modules.
- Customer relationship tools, loyalty, reports and exports.
- Multi-branch controls and consolidated reporting for eligible plans.

Platform administration is a separate privileged workspace with strict support access, dual control, audit logging and tenant isolation.

## 4. Subscription and monetization principles

AMAL's public discovery layer can attract customers and help businesses get found. Business management capabilities are private and subscription-controlled.

Use three paid plan families, with exact prices and entitlements to be validated with Jimma pilot businesses before publication:
- **Standard — Digital Business Presence:** business profile, digital menu, QR, essential updates and basic visibility.
- **Premium — Customer Growth and Sales:** growth tools such as promotions, richer insights, customer engagement, and eligible ordering capabilities.
- **Premium++ — Complete Business Operating System:** advanced POS/billing, staff, inventory, multi-branch, finance/reporting and automation capabilities.

Do not publish unapproved prices or promise that every module is included in every tier. Define limits and add-ons transparently. Subscription payment is separate from customer-to-business payment. AMAL does not hold or process customer order payments in the initial product model; customers pay the business directly using the business's supported Ethiopian payment methods. Any later payment integration requires a separate legal, operational and security review.

## 5. Recommended phased delivery

### Phase 1 — Revenue-first QR + digital menu (release target)
- Owner registration/login and first-business setup.
- Tenant-safe categories and products.
- Publish/unpublish workflow and public mobile menu.
- Real downloadable QR linking to the canonical menu URL.
- Business profile essentials, clear ETB prices, EN/Amharic/Afaan Oromo-ready content.
- Basic scan/menu analytics with privacy-safe aggregation.
- Responsive owner portal and customer menu, including low-bandwidth behavior.
- Subscription activation workflow and manual verification controls only where required.
- Support onboarding and business menu migration.

### Phase 2 — Public discovery and business content
- Public directory, search, categories, verified business profiles.
- Business posts, photos, short clips and offers.
- Moderated reviews and reporting tools.
- Social share links and campaign attribution.
- Local discovery ranking based on relevance, distance when consented, quality and freshness; clearly label promoted placements.

### Phase 3 — Orders and service operations
- Pickup and dine-in ordering.
- Table identifiers, order status and customer notifications.
- Staff order queue and kitchen order tickets/display.
- Merchant-controlled availability, cancellation and refunds policy.
- Delivery as a later integration: delivery zones, assignment, fees, proof of delivery and support.

### Phase 4 — POS, billing and business operations
- POS checkout, receipts, discounts, taxes/charges configurable for applicable local rules.
- Cash, bank transfer and supported Ethiopian payment recording.
- Split bills, table transfers, void/refund approvals and shift close.
- KOT/KDS, order reconciliation and offline-tolerant workflows.
- Inventory, ingredient/recipe deductions, supplier purchasing and waste.
- Branch-level and consolidated sales reports.

### Phase 5 — Growth, intelligence and ecosystem
- Loyalty, repeat-visit campaigns and customer segments with consent.
- AI-assisted menu writing, translation, food-photo guidance and sales summaries.
- Forecasting only when sufficient clean business data exists.
- Integrations and APIs for accounting, delivery and other systems.
- Multi-branch enterprise controls.

## 6. Architecture and quality requirements

- Keep one canonical tenant-aware business/catalog/order domain model.
- Public APIs return only explicitly public fields; never leak plan, analytics, internal IDs, staff or payment metadata.
- Enforce authorization in backend services and PostgreSQL RLS; never rely on hidden UI controls.
- Keep public menu reads fast, cacheable and resilient on low bandwidth.
- Use audit logs for sensitive actions; dual control for support access and privileged financial actions.
- Idempotent order/payment-record operations and immutable transaction/audit history.
- Separate customer payment records from AMAL subscription billing.
- Design for Africa/Addis_Ababa time zone, ETB, local bank/Telebirr/CBE Birr workflows and multilingual content.
- Collect only necessary customer data; provide consent, retention, export and deletion controls.
- Add accessibility, backup/restore, monitoring, rate limits, abuse controls and incident response before production.

## 7. Launch gates and measures

Do not call AMAL production-ready until all are true:
1. CI passes and the live Neon runtime integration test runs against a dedicated least-privilege role.
2. Fresh-database migration rehearsal and backup/restore test pass.
3. Production secrets, verified email provider, hosting, DNS, TLS and CORS are configured.
4. Live browser E2E tests pass for owner onboarding, menu editing, publishing, QR scan and public menu.
5. Tenant-isolation tests prove one business cannot read or mutate another business's data.
6. Security review covers authentication, authorization, rate limiting, abuse, audit and recovery.
7. Pilot businesses validate the workflow on real Android phones and weak connections.
8. Support, incident handling, privacy notice, terms and subscription terms are ready.

Track activation time, published menus, QR scans, menu load success/time, owner weekly active usage, menu update frequency, support tickets, subscription conversion, churn, and revenue. For later modules track order completion, ticket time, cancellations, stock variance and repeat purchase.

## 8. Explicit non-goals for the first release

- Do not build a TikTok-scale social network, open messaging platform, delivery fleet, full accounting suite or complex AI agent system before validating the QR/menu business.
- Do not add customer checkout/payment processing without a separately approved compliance and payment architecture.
- Do not expose private billing, staff, analytics or customer records on public pages.
- Do not deploy or change production infrastructure until the release gates are met.

## 9. Current engineering status (2026-12-17)

- The staging CI workflow run `49929562583` completed successfully, including backend typecheck/tests, frontend syntax checks, disposable PostgreSQL migrations, tenant/security smoke tests, deployment configuration validation and Docker image builds.
- The optional live Neon integration test was skipped because `AMAL_NEON_RUNTIME_DATABASE_URL` is not configured. It is not counted as a pass.
- PR #1 remains open and draft. It has not been merged.
- No production database or production deployment has been changed.
- Remaining release blockers include live Neon runtime verification, verified email delivery, hosting/DNS/TLS/CORS, live browser E2E, and a clean fresh-database migration/restore rehearsal.

---
This document is a product direction and staged roadmap. It does not authorize adding all future modules to the first release.
