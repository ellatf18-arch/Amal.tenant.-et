# AMAL — FINAL APPLICATION VISION PROMPT
(Use this to generate clickable mockups / a visual prototype of the finished AMAL product. It describes what the final product looks like, feels like and does, screen by screen.)

---

## 1. WHAT TO CREATE
Design the complete visual experience of **AMAL (أمل — Hope)**, "ONE PLATFORM. INFINITE POSSIBILITIES.": one intelligent platform for restaurants, coffee houses, hotels, juice shops, fast food, bakeries and traditional Ethiopian food businesses. First market: Jimma, Ethiopia.

Deliver: a connected set of high-fidelity screens (mobile-first, plus desktop dashboards), a flow map showing how the five experiences connect, and a design system sheet.

**Rules for this task**
- Design and mockups only. No production code, no real services, no real payments, no real accounts.
- All data is FICTIONAL (invented business names, people, phone numbers, prices in ETB). Never use real businesses or real customers.
- Every screen carries a phase badge: **LIVE (Phase 1–2)** or **FUTURE (Phase 3–6)**. Future screens are shown as "preview" and visibly marked "Coming later". The first release is only Phase 1 (foundation/admin) and Phase 2 (standard digital presence).
- Prices and limits shown are PLACEHOLDERS, labelled "example, not final".

## 2. BRAND AND LOOK
- Colors: Forest #08261B, Pine #0F3D2E, Emerald #15803D, Mint #22C55E, Gold #F5B82E (Gold only for highlights, premium badges, key buttons). Off-white and soft gray for readable surfaces.
- Type: Plus Jakarta Sans (Latin), Noto Sans Ethiopic (Amharic).
- Feel: modern, premium, calm, trustworthy. Public site and customer pages are light and warm; business and admin dashboards offer a dark Forest theme with Mint accents.
- Layout: bento-grid dashboards, KPI cards, simple charts, clean tables, generous spacing, large tap targets (44px+), strong contrast (WCAG AA), light images (low-bandwidth friendly, skeleton loaders).
- Languages: English, Amharic (አማርኛ), Afaan Oromo, with a visible language switcher on every surface. Show one key screen in all three languages. Currency "ETB 120".
- Logo idea: a rising leaf/sun mark in Mint and Gold on Forest, with the Arabic-script أمل beside the wordmark.

## 3. THE FIVE EXPERIENCES (and how they connect)
1. **Public AMAL website** — introduces AMAL, signs businesses up.
2. **Customer experience** — what diners/guests see (storefronts, QR menus).
3. **Business workspace** — the owner/manager control room.
4. **Employee workspace** — a limited view for staff.
5. **Platform administration** — AMAL's internal control room.

Draw a diagram: public site → business signs up → business workspace builds storefront → QR code printed → customer scans → customer sees storefront/menu → business sees stats; employees join by invitation; platform admin oversees tenants without seeing private data by default.

## 4. SCREENS TO DESIGN

### A. Public AMAL website (LIVE)
- Home: hero "One platform. Infinite possibilities." with a phone mockup of a Jimma café menu, "Start free" and "See a demo" buttons, category tiles, 3-step "How it works" (Create profile → Add menu → Print QR), pricing teaser, trust strip (security, Amharic/Oromo support, works on slow connections).
- Features, Business categories (7 tiles), Pricing (STANDARD / PREMIUM / PREMIUM++ comparison, example numbers), How it works, About, Help/Support, Contact, Legal & Privacy.
- Business registration: choose "I own a business" → email/password or Google sign-in → verify email → business setup wizard. Note: choosing owner path never grants access to an existing business; joining one needs an invitation.
- Demo mode: clearly labelled "Demo — fictional data only".

### B. Customer experience (LIVE for browsing; ordering/reservations = FUTURE)
- Scan QR → opens storefront in under 3 seconds on a basic phone.
- Business storefront: cover photo, logo, name, open/closed status, hours, address with map link, phone/WhatsApp/Telegram contact buttons, language switch.
- Digital menu: sticky category chips, product cards (photo, name in 3 languages, description, ETB price, availability badge "Sold out"), search, fasting/non-fasting (ጾም/ፍስግ) filter for Ethiopian food, simple size/option display.
- Product detail sheet.
- Business discovery list (browse Jimma businesses by category).
- FUTURE previews: add-to-cart and order, table reservation, optional customer account with own order history (only the customer's own records), loyalty card.
- Privacy: no other customer's data, no business internals visible.

### C. Business workspace (owner/manager)
LIVE (Phase 2):
- Onboarding wizard (6 steps): business type, name/logo, hours and location, categories, first 5 products, QR preview. Progress bar and "storefront 80% complete" checklist.
- Dashboard (bento): storefront completion, QR scans (7/30 days), top viewed items, language split, simple trend chart, "next best action" card.
- Business profile editor. Categories manager (drag to reorder).
- Catalog: product list/grid, add/edit product (photo upload, name and description in 3 languages, price in ETB, availability toggle, category, tags).
- QR management: generate QR, choose style with AMAL/business logo, download PNG/PDF poster, table-tent and sticker layouts, scan statistics.
- Public page preview ("see what customers see") on phone frame.
- Settings: profile, languages, team invites (basic), data export.
- Subscription page: current plan STANDARD, usage meters (e.g. "18 of 30 products — example"), upgrade card.
- Upgrade flow with MANUAL BANK PAYMENT: choose plan → bank transfer instructions with unique payment reference → upload receipt (stored privately) → status "Pending review" → "Approved by AMAL" → plan active. Show that screenshots alone never activate a plan.
FUTURE (marked): Orders board, reservations calendar, customer list, promotions, loyalty, sales reports (Premium); branches, inventory, suppliers, purchasing, expenses, financial reports, approvals (Premium++).

### D. Employee workspace (LIVE for invitation/permissions; operations = FUTURE)
- Invitation email → accept → pick account → see only assigned business.
- Role-scoped home: e.g. "Menu editor" sees catalog only; "Manager" sees catalog + stats; no billing or owner settings.
- Access-revoked screen. Schedule and task views as FUTURE previews.

### E. Platform administration (LIVE, Phase 1)
- Overview dashboard: tenants, new signups, plan distribution, pending payment reviews, support requests, security alerts.
- Tenant directory (search/filter; shows business name, plan, status, NOT private data).
- Account and membership management.
- Subscription configuration: STANDARD limits editor (clearly labelled draft, founder approval needed).
- Payment review queue: receipt viewer, payment reference match, duplicate-detected warning, approve/reject with reason, audit entry.
- Audit log (who, what, when, from where), filterable.
- Support access: "Request temporary access" form requires reason, approver, time limit; active grants show countdown; every view is logged.
- Security monitoring: failed logins, rate-limit hits, suspicious activity.
- Platform configuration.

## 5. STATES AND DETAILS EVERY SCREEN NEEDS
Empty state with a helpful next step; loading skeleton; error with plain-language fix; offline banner ("You're offline — showing saved menu"); success confirmation; permission-denied screen; slow-network mode (reduced images). Form validation messages in all three languages.

## 6. SAMPLE FICTIONAL DATA
- **Kebena Coffee House** (café, Jimma): macchiato ETB 55, spris ETB 60, buna with spice ETB 35, sambusa ETB 25.
- **Abay Restaurant** (restaurant): shiro ETB 150, doro wat ETB 380, tibs ETB 320, fasting platter ETB 200.
- **Genet Bakery**: bread, birthday cake order, kolo packs.
- **Jimma Grand Hotel** (hotel profile): room types and rates, amenities, contact (hotel operations = FUTURE).
- **Sweet Mango Juice Bar**: avocado/mango layered juice, sizes with ETB prices.
(All names invented for demonstration.)

## 7. FLOW SCENARIOS TO SHOW END-TO-END
1. A Jimma café owner signs up, builds a storefront in under 15 minutes, prints a QR poster.
2. A customer scans the QR on a table, reads the menu in Afaan Oromo, taps the phone button.
3. The owner sees scans and top items next day.
4. The owner upgrades to Premium by bank transfer; the AMAL admin reviews and approves; features unlock.
5. A manager is invited, sees only what the role allows; later access is revoked.
6. Support needs to help a business: admin requests time-limited access; audit trail records it.

## 8. DELIVERABLES
1. Screen set per section above (mobile + desktop where relevant).
2. Five-experience connection diagram.
3. Design system sheet (colors, type, buttons, cards, tables, charts, badges, empty states).
4. The three-language comparison of the customer menu screen.
5. Phase map: every screen tagged LIVE or FUTURE.
6. A short list of assumptions you made.

Quality bar: it must look like a real, finished, premium product that a Jimma café owner could understand in one minute, while staying honest about what exists in the first release.
