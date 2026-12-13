# AMAL 2027 (أمل) — Technical Architecture & Operations Documentation

**Tagline:** ONE PLATFORM. INFINITE POSSIBILITIES.  
**Origin Market:** Jimma, Oromia, Ethiopia (`Amal.et`) → Global  
**Commercial MVP Lock:** Digital Menu + ISO/IEC 18004 Scannable QR Codes (`/m/<slug>`)

---

## 1. Product Vision vs Commercial MVP Boundaries
- **LIVE Commercial MVP:** Public Website, Zero-login Customer Discovery & Storefront (`/m/<slug>`), Business Workspace (Profile, Categories, Products, Photo/Video Media, ISO QR Studio PNG/PDF Export, Staff Invites/Revocation, Manual Bank Upgrade Submissions), Employee Workspace (Role-scoped operations), and Platform Admin (Metadata-only directory, Duplicate-checked Payment Review Queue, Dual-Controlled Support Access, Audit Log).
- **FUTURE (Phase 4–5):** Online Ordering, Table Reservations, Loyalty Rewards, Organization/Multi-Branch Operations, Inventory, Procurement, Financial Accounting, and Hotel PMS Operations.

## 2. Six-Experience Ecosystem
1. **Public Website (`PublicSiteScreen`)** — Marketing, 7 hospitality categories, honest phase comparison, configurable ETB pricing, and persisted support inquiry form.
2. **Customer Experience (`CustomerExperienceScreen`)** — Zero-login discovery and `/m/<slug>` storefronts powered strictly by `PublicStorefrontDto`, 3-language toggle (`EN` / `አማ` / `OM`), dietary filters, favorites, Reduced-Data Mode, real phone/WhatsApp/Telegram/Map intents, direct non-custodial Telebirr/CBE display, and `ProductMediaStage` with `VideoView`.
3. **Business Workspace (`BusinessWorkspaceScreen`)** — Dark Forest workspace with real Room-backed CRUD, `PickVisualMedia` attachments, `EntitlementEngine` quota enforcement, ISO QR PNG/PDF export via `FileProvider`, staff invitations/revocation, and manual bank transfer submission.
4. **Staff / Employee Portal (`EmployeeWorkspaceScreen`)** — Strictly membership-driven (`PENDING` invite claim, `MENU_EDITOR` vs `MANAGER` permission scope, immediate `REVOKED` block).
5. **Organization & Multi-Branch (`OrganizationWorkspaceScreen`)** — `Organization -> Business -> Branch -> Department` hierarchy (`FUTURE` / `PREMIUM++` gated).
6. **Platform Admin (`PlatformAdminScreen`)** — Metadata-only tenant list (`AdminTenantMetadata`), manual bank review queue with anti-self-approval, dual-controlled support access grants with live countdown and auto-expiry, and Addis Ababa (`EAT`) audit stream.

## 3. Database Architecture (Room Local + PostgreSQL RLS Migrations)
- **Android On-Device:** Room SQLite (`AmalDatabase`, 16 entities) + DataStore (`AmalPreferences`).
- **Backend Deliverable (`/backend/db/migrations/`):**
  - `001_initial_amal_schema.sql`: 30+ normalized tables (`price_etb_cents`, `TIMESTAMPTZ`, `public_storefronts` view excluding PII/analytics).
  - `002_rls_policies.sql`: `amal_app_runtime` (`NOBYPASSRLS`) role, `FORCE ROW LEVEL SECURITY`, `SET LOCAL app.current_user_id` isolation, dual-approved unexpired support grants.
  - `003_seed_dev.sql`: Isolated dev categories, roles, and entitlement tiers.

## 4. API & Mobile Web Storefront
- **OpenAPI v1:** `/backend/api/openapi.v1.yaml` paired with Retrofit interface `AmalApiService`.
- **Static Web Storefront:** `/web-menu/` (`<15 KB` HTML/CSS/JS zero-install mobile storefront for `https://amal.et/m/<slug>`).

## 5. Security, Auth, RBAC & Isolation
- Passwords hashed with `PBKDF2WithHmacSHA256` (`PasswordHasher`); session and reset tokens stored as SHA-256 digests.
- `AuthorizationGuard` checks authenticated session, expiry, `activeBusinessId`, `MemberRole`, and `REVOKED` status on every tenant write.
- Dual-controlled support access enforces `approverUserId != requesterUserId` and automatic expiration.

## 6. Verification Notes & Environment Honesty
- Remote PostgreSQL/Neon server, live SMTP email delivery, and live hosted `/api/v1/` deployment are **not** provisioned in this offline Android build container (`BLOCKED` until infrastructure authorization).
- All local persistence, RBAC, QR encoding, and UI flows run against Room + DataStore on-device.
