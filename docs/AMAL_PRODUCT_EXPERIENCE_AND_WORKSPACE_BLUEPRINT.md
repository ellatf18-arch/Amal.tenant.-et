# AMAL — Product Experience, Workspace & Interaction Blueprint

**Version:** 1.0  
**Date:** 2026-12-17  
**Market:** Jimma, Oromia, Ethiopia  
**Product:** AMAL — One Intelligent Platform for Every Food and Hospitality Business

## Executive product decision

AMAL is a connected hospitality operating platform with three distinct surfaces:

1. **Public discovery and guest experience** — no account required to scan a QR code, view a business's public profile, and browse that business's menu.
2. **Private business workspace** — each business has an isolated workspace. Owners invite named employees and assign least-privilege roles. Subscription entitlements govern private modules.
3. **AMAL platform control plane** — platform staff manage onboarding, subscriptions, support and system health with audited, narrowly scoped privileges.

The first commercial release remains **Digital Business Presence: mobile menu + real QR + business profile essentials**. Ordering, POS, delivery, social media, chat, payments, video and automation are designed as later modules with shared foundations, not rushed into the first release.

## 1. Product experience map

### Public customer journey
- Customer scans a printed QR code with the phone's native camera or opens a shared URL.
- Canonical URL: `https://amal.et/m/<business-slug>`.
- The page loads that business only: its public name, logo, cover, open status, menu categories, products, prices, images and public contact/action links.
- It never shows owner tools, employee names, internal sales, stock, subscriptions, customer lists, private reviews, or another business's menu.
- Guest ordering may be enabled in a later phase. Account creation is optional until a feature genuinely requires it.
- If the network is weak, show cached public menu content with a clear “last updated” time and an offline/stale warning; do not pretend a queued order has been accepted.

### Owner journey
- Owner registers, verifies their identity/contact channel, creates or claims a business, and becomes its initial OWNER.
- Owner configures profile, menu, QR and publication status.
- Owner invites employees by their own username/email/phone identity, selects a role and branch, and issues a one-time invite or temporary credential.
- Employee must set a private password on first sign-in. Never distribute one shared owner password to a whole team.
- Owner sees business performance and plan entitlements. The owner can revoke sessions and staff access.

### Employee journey
- Employee signs in to a dedicated role-based workspace, not the platform administrator area.
- The app shows only assigned branch, tasks and permitted modules.
- A waiter sees tables and assigned service tasks; cashier sees checkout and payment recording; kitchen sees tickets; menu editor sees catalog tools; delivery staff sees assigned deliveries.
- A user can hold more than one explicit role, but permissions are the union of approved scoped grants, not an unrestricted generic staff role.

### Platform admin journey
- Separate admin hostname/application surface and separate authorization policy.
- Admin can review business onboarding, subscription status, support requests, abuse reports and operational health.
- No routine access to business passwords, private customer content, or full tenant records.
- Exceptional support access is time-limited, reason-coded, least-privilege, approved, and fully audited. Sensitive financial or identity actions require dual control.

## 2. Screen architecture and visual direction

### Global design system
- Forest `#08261B`, Pine `#0F3D2E`, Emerald `#15803D`, Mint `#22C55E`, Gold `#F5B82E`, Warm Off-white `#FAF9F5`.
- Plus Jakarta Sans for Latin; Noto Sans Ethiopic for Amharic.
- English / አማ / Afaan Oromo language control.
- Mobile-first, large tap targets, strong contrast, accessible labels, clear empty/loading/error states.
- Bottom navigation on mobile; compact sidebar on larger screens. Keep no more than five primary navigation items visible at once; place advanced configuration in contextual settings.
- Every screen prioritizes one primary action. Use progressive disclosure instead of showing every module at once.

### Public customer screen
Header: business logo + name, branch/location, open/closed label, language selector.  
Hero: optional lightweight cover image; avoid autoplay video.  
Actions: Call, directions, WhatsApp/contact, share.  
Menu: category chips, searchable products, product cards with name, description, price in ETB, availability and optional compressed image.  
Footer: business contact and AMAL attribution.  
Do not display AMAL-wide social feeds, other businesses, private ratings, or owner analytics on a QR landing page.

### Owner home screen
Top: selected business/branch, subscription badge, notification center.  
Primary cards: today's orders (when ordering is enabled), menu status, QR scans, profile completeness.  
Quick actions: Edit menu, preview public page, download QR, invite staff.  
Activity: recent menu changes and security events.  
Navigation: Home, Menu, Customers/Orders (only if enabled), Growth, Settings. Modules hidden or shown as locked previews according to plan; never expose data before entitlement checks.

### Waiter screen
Large table/area selector, assigned tables, active tickets, add item, modifiers/notes, send to kitchen, request bill, hand over table. No payroll, subscription, business-wide reports or admin controls.

### Cashier screen
Open orders, table/queue, bill preview, discount requiring permission, split/merge bill if enabled, record payment method, print/share receipt, close transaction. Refunds, voids, cash drawer opening and end-of-shift reconciliation require explicit elevated permissions and audit reasons.

### Kitchen screen
High-contrast, large ticket cards, new/in-progress/ready states, elapsed time, item modifiers and allergy notes. Minimal navigation, no marketing distractions. Status changes are timestamped and attributable.

### Manager screen
Operational overview, staff/shift, menu availability, orders, service metrics and branch reports. Cannot change ownership, platform subscription, or privileged support settings unless separately granted.

### Platform admin screen
System health, onboarding queue, subscription verification, tenant lookup with limited metadata, support approvals, abuse queue, audit trail and feature-flag controls. Every cross-tenant action requires explicit purpose and is logged.

## 3. Role-based access model

Roles are templates; permissions are the actual enforcement unit. All permissions are checked server-side on every request, scoped to tenant and branch. Deny by default.

| Role | Default permitted scope | Must not have by default |
|---|---|---|
| Owner | Full business administration for owned tenant; invite/revoke staff; plan/billing administration for that business | Other tenants; AMAL platform secrets |
| Business admin/manager | Operations, menu, staff within delegated scope, reports | Ownership transfer, platform admin, subscription payment methods unless granted |
| Menu editor | Categories, products, images, availability | Orders, cash, staff, customer exports |
| Waiter/service staff | Assigned tables, create/update service orders, request bill | Cash reconciliation, payroll, subscription, other branches |
| Cashier | Checkout, payment recording, receipts, shift cash tasks | Menu pricing or refunds/voids unless separately granted |
| Kitchen staff | Kitchen tickets and preparation status | Customer PII, financial reports, subscriptions |
| Delivery staff | Assigned delivery details and status | Full customer list, business finance, unrelated orders |
| Marketing staff | Public content, offers and aggregate campaign metrics | POS, staff, private customer data unless explicitly consented |
| Accountant | Financial records/reports and permitted exports | Menu publishing, staff access administration, support tools |
| AMAL support | Narrow, time-bound, approved support metadata/actions | Silent tenant impersonation or unrestricted data access |
| AMAL platform admin | Platform-wide operational control under audited privileged workflow | Direct password access; unlogged data browsing |

Permission keys should be explicit, e.g. `menu.read`, `menu.write`, `orders.create`, `orders.assign`, `orders.complete`, `pos.checkout`, `pos.void`, `pos.refund`, `cash.close_shift`, `staff.invite`, `staff.role.assign`, `reports.view`, `customers.export`, `subscription.manage`, `support.access.request`. Scope each grant by tenant, branch, resource and expiry where appropriate.

## 4. Core module map and dependencies

### Foundation (required before expansion)
- Identity, session management, email/phone verification, password reset, session revocation.
- Tenant and branch model, memberships, role templates and permission grants.
- Audit log, feature entitlements, subscription ledger and usage limits.
- Public/private API separation, RLS and tenant-scoped file storage.
- Notifications, localization, accessibility, monitoring, backup/restore and security response.

### Digital presence
- Business profile, location/contact/hours, menu categories and items, variants/add-ons/allergen notes.
- QR creation, download, regenerate/revoke, scan analytics and canonical menu route.
- Lightweight photo upload, compression, responsive image variants and moderation.
- Public SEO/share metadata and multilingual menu content.

### Orders and service operations
- Dine-in, takeaway and pickup orders; table/queue management; order state machine.
- Kitchen Order Tickets (KOT) and Kitchen Display System (KDS).
- Waiter, cashier and kitchen workflows; receipts; discounts; split bills; shift close.
- Delivery partner integration later, with service zones, quote, assignment, tracking and proof of delivery.

### POS, billing and inventory
- POS checkout, receipt numbering, configurable tax/service charge rules after local accounting/legal validation.
- Payment recording by cash, bank transfer and approved provider references.
- Refund/void approvals, immutable ledger, cash drawer and reconciliation.
- Inventory ingredients/recipes, stock movements, purchasing, waste and low-stock alerts.
- Never equate an order payment record with AMAL subscription payment.

### Social, media and messaging
- Business-owned posts, photos, short videos, offers, events, comments/reviews and moderation.
- Public discovery feed is opt-in and separate from QR menu view.
- Media pipeline: direct-to-object-storage uploads using short-lived signed URLs; type/size validation; malware scanning where available; image resizing; video transcoding into adaptive low/medium renditions; thumbnails; captions/subtitles; moderation; tenant-scoped access.
- In-app business/customer chat only after consent, abuse controls, reporting/blocking, retention rules and support capacity exist.
- External social publishing should use official OAuth/API scopes for connected business accounts. TikTok Content Posting API supports authorized photo/video direct posts or drafts; Meta has separate Instagram/Facebook/Messenger/WhatsApp APIs and permissions. Do not scrape or automate consumer accounts.
- WhatsApp is a business messaging channel; use approved WhatsApp Business Platform capabilities and templates. Do not promise unrestricted personal WhatsApp access or video calls through AMAL's integration.
- Native voice/video calling inside AMAL is a separate real-time communications project requiring WebRTC/SFU, TURN, consent, moderation, call signaling, bandwidth controls and ongoing infrastructure cost. Defer it; link to supported external contact channels first.

### Payments and financial integrations
- Initial policy: AMAL does not process or hold customer order money. Customer pays the business directly through its supported Ethiopian methods; the business records/validates receipt.
- Telebirr provides a developer portal with payment integration options; production use requires merchant onboarding, credentials, sandbox tests, signed callback verification, reconciliation and commercial approval.
- Bank and wallet integrations vary by provider; never assume every bank exposes a public API. Use only contracted, documented integrations or a vetted payment aggregator after due diligence.
- If AMAL later collects/settles funds, conduct a separate legal/regulatory review and obtain required agreements/approvals before implementation.
- AMAL subscription payment is its own flow, initially manual bank verification with maker/checker review; no automatic activation from screenshots.

### Automation and AI
- Trigger/action automation for low stock, new orders, shift close, menu translation and scheduled promotions.
- Human approval for refunds, staff role changes, mass messages, financial actions and customer-impacting campaigns.
- AI assists with copy, translation, image alt text and aggregate insights; it must not invent stock, price, payment status or order completion.

## 5. Subscription and entitlement model

Paid business plans:
- **Standard — Digital Business Presence:** profile, digital menu, QR, basic content and essential visibility.
- **Premium — Customer Growth and Sales:** campaigns, enhanced analytics, customer engagement and eligible ordering capabilities.
- **Premium++ — Complete Business Operating System:** POS/billing, staff operations, inventory, advanced reporting, branches and automation.

All prices, usage quotas, media limits, staff seats, branches and included modules must be explicitly configured and tested before public sale. No invented prices in the UI. Public customers do not need a paid account to scan a menu. Employee access is granted by the business and constrained by the business plan and role. An owner cannot use a plan entitlement to bypass tenant or role permissions.

Entitlement decision sequence: authenticate (if private feature) → resolve active membership → verify tenant/branch scope → check permission → check subscription entitlement/limit → execute → audit. A missing or expired entitlement denies the paid feature but must not break the public menu.

## 6. Low-bandwidth and unreliable-network design

- Build the customer menu as a lightweight responsive PWA. Initial critical render should not wait for large images, social feeds or analytics.
- Serve modern responsive image sizes, WebP/AVIF where supported, lazy-load below-the-fold images, and avoid autoplay video.
- Cache app shell and last-known public menu with version/time metadata. Do not cache private pages or authenticated API responses in shared/public caches.
- Use stale-while-revalidate for public catalog assets only; short freshness window and explicit stale indicator for menu/prices/availability.
- Owner/staff app may keep a local draft queue for safe, idempotent actions; show pending/synced/failed states. Never silently queue a payment, refund, order acceptance or stock decrement as if it were committed.
- For POS offline mode, create a separately designed local transaction journal with unique idempotency keys, conflict handling, device registration, reconciliation and clear “offline sale” state. Do not claim full offline payment processing.
- Respect data-saver mode; user-controlled image quality; no mandatory video; compressed JSON; pagination; retry with exponential backoff; avoid polling loops; batch analytics.
- Gracefully handle old Android browsers and slow devices. Test on real low-end Android hardware and weak mobile networks in Jimma.

## 7. QR scanner and QR menu behavior
- A QR printed by AMAL is a URL QR, readable by the phone's native camera without requiring an AMAL app.
- The AMAL owner app may optionally include an in-app scanner for staff/admin workflows using camera permission only when user initiates scanning.
- QR resolution is server-controlled and returns one public business menu. It must not contain credentials, access tokens, internal tenant IDs or payment secrets.
- Rotating/revoking QR links is explicit and auditable; avoid breaking already printed codes without a redirect/migration plan.

## 8. Security and privacy requirements
- Ethiopian Personal Data Protection Proclamation No. 1321/2024 is in force; obtain qualified local legal review for controller/processor obligations, lawful basis, notices, rights, retention, breach handling and cross-border processing.
- Tenant isolation must be enforced in API authorization, PostgreSQL RLS, object storage, caches, search indexes, background jobs, exports and analytics.
- Never trust tenant IDs or role names supplied by the client. Derive membership and scope from verified server-side identity.
- Use non-owner, non-BYPASSRLS runtime DB roles. PostgreSQL superusers and BYPASSRLS roles bypass row policies; table owners normally bypass RLS unless forced.
- No shared staff passwords. Individual identities, temporary invite, forced password change, rate limits, session revocation and optional MFA for privileged roles.
- Audit role changes, exports, refunds, voids, support access, subscription decisions and administrator actions.
- Encrypt transport and sensitive data at rest; secrets in secret manager only; redact logs; retention schedule and data export/deletion workflows.
- Test negative paths: tenant A cannot access tenant B by changing URL, body, query, object key, cache key, report, job ID or websocket channel.

## 9. Quality, release and operating metrics

Release checks:
1. Fresh database migration and restore rehearsal pass.
2. Runtime DB role is least privilege; RLS is tested with real runtime credentials.
3. Automated authorization matrix tests cover every role and sensitive action.
4. Cross-tenant API, storage, cache and background-job isolation tests pass.
5. Customer QR scan to public menu works on Android, no app install/login, weak network.
6. Owner onboarding, staff invitation, role change/revocation and menu publish E2E pass.
7. Payment and subscription flows are reconciled and auditable; no screenshot-only automatic activation.
8. Accessibility, localization, backup, monitoring, incident response, terms/privacy and support runbooks are ready.
9. Live staging smoke tests and security review pass before production approval.

Metrics: QR scan-to-menu success, p75/p95 menu load time on mobile, publish success, owner activation time, menu freshness, active businesses, paid conversion/churn, order acceptance/completion, kitchen ticket time, cash variance, stock variance, repeat purchase and support response.

## 10. Suggested build order

**Release A:** QR + public menu + owner portal + identity/membership + tenant isolation + subscription foundations.  
**Release B:** public directory, verified business pages, photo gallery, business posts and moderation.  
**Release C:** dine-in/takeaway ordering, waiter, kitchen and cashier flows.  
**Release D:** POS, billing, shift close, inventory and reports.  
**Release E:** delivery partners, WhatsApp/Meta/TikTok authorized integrations, loyalty and campaigns.  
**Release F:** automation, AI assistants, multi-branch enterprise and optional real-time communications.

This sequence is intentionally designed to keep the customer menu simple while the private product grows into a full business operating system.

## 11. Current repository/release context to reconcile before implementation

The previously tracked repository was `ellatf18-arch/Amal.tenant.-et`, branch `feature/amal-staging-ci-security-audit`, PR #1 draft. A separate Ronda workspace currently lists `abdmesu-maker/amal-platform` on `main`; this is a different repository and must not be treated as the active PR branch without explicit reconciliation. The previous CI run passed the disposable validation suite but skipped live Neon integration because its runtime secret was absent. Runzumi currently has no workspace consent; neonloops workspace has no connected app connectors. No production deployment or production database change is authorized by this blueprint.

## Research references
- Ethiopia Ministry of Justice — Personal Data Protection Proclamation No. 1321/2024: https://justice.gov.et/en/law/personal-data-protection-proclamation/
- OWASP — Multi-Tenant Security Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Multi_Tenant_Security_Cheat_Sheet.html
- OWASP — Authorization Cheat Sheet: https://cheatsheetseries.owasp.org/cheatsheets/Authorization_Cheat_Sheet.html
- PostgreSQL — Row Security Policies: https://www.postgresql.org/docs/current/ddl-rowsecurity.html
- Ethio telecom — telebirr Developer Portal: https://developer.ethiotelecom.et/user/product
- Meta — WhatsApp Business Platform: https://developers.facebook.com/documentation/business-messaging/whatsapp/overview
- Meta — Instagram Messaging: https://developers.facebook.com/documentation/business-messaging/instagram-messaging/
- TikTok — Content Posting API: https://developers.tiktok.com/docs/en/content-posting-api-overview
- MDN — PWA offline/background operation: https://developer.mozilla.org/en-US/docs/Web/Progressive_web_apps/Guides/Offline_and_background_operation
- MDN — PWA caching: https://developer.mozilla.org/en-US/docs/Web/Progressive_web_apps/Guides/Caching
- Restaurant POS 2026 feature checklist (secondary vendor source): https://posbytz.com/en/blog/restaurant-pos-software-features/

