# AMAL — Complete Master Project Blueprint

**Version:** 1.0  
**Date:** 2026-12-17  
**Project:** AMAL (أمل — Hope)  
**Tagline:** ONE PLATFORM. INFINITE POSSIBILITIES.  
**Positioning:** One Intelligent Platform for Every Food and Hospitality Business.  
**Initial market:** Jimma, Oromia, Ethiopia  
**Long-term market:** Ethiopia and international markets  
**Repository:** ellatf18-arch/Amal.tenant.-et

---

## 1. Executive direction

AMAL is a modular, multi-tenant business platform intended to help food, hospitality and other approved businesses establish a digital presence, reach customers and manage operations through one connected system.

The company must not attempt to commercialize every planned module at once. The first commercial product is a focused **Digital Menu + QR** service for Jimma businesses. Its purpose is to win real customers, validate willingness to pay, establish recurring revenue and create a practical foundation for the larger platform.

A customer scans a QR code using an ordinary phone camera and opens a mobile web menu at `amal.et/m/<business-slug>`. The customer does not need to install an app or create an account to view the public menu.

**Strategic sequence:** establish the business → validate the first paid use case → build a secure shared platform foundation → expand modules based on customer demand and revenue → expand geographically.

This blueprint is the top-level management plan. The existing `docs/PL5_MASTER_WORKING_PLAN.md` remains the detailed technical execution companion and must be reconciled with this wider business-and-product plan rather than treated as the whole AMAL strategy.

## 2. Vision, mission and outcomes

### Vision
Make AMAL a trusted, intelligent and extensible digital operating platform that helps businesses of different sizes manage their digital presence, customers and operations.

### Mission
Provide practical, affordable, locally usable digital tools, beginning with food and hospitality businesses in Jimma and expanding through evidence-led product development.

### Outcomes
1. Businesses can create and maintain a useful digital presence.
2. Customers can discover and interact with businesses through simple mobile experiences.
3. Business owners can manage authorized operations without exposing one tenant's data to another.
4. AMAL earns sustainable revenue and funds its own product expansion.
5. The platform can add sectors, languages, regions and integrations without rebuilding its core.

### Non-goals for the first release
- Do not build a full social network, chat platform, video-call system, delivery network or general marketplace before the first commercial product is validated.
- Do not process or hold customer order funds in the initial model.
- Do not claim planned or mock screens are live capabilities.
- Do not deploy or alter production infrastructure without a separate release approval.

## 3. Customers and market entry

### Initial customer segments
- Restaurants and traditional-food businesses
- Coffee houses and cafés
- Hotels with food and beverage operations
- Juice shops and beverage businesses
- Bakeries
- Fast-food and takeaway businesses

### Initial customer problem hypotheses
- Printed menus are costly to update and replace.
- Customers need quick access to accurate menus on their phones.
- Owners need a simple way to update items, prices, availability and business information.
- Small businesses may lack time, technical skills or budget for custom websites.
- Businesses need a practical digital presence that works on common Android phones and limited mobile data.

These are hypotheses to validate through interviews and pilot observations, not assumed market facts.

### Market discovery programme
For each segment:
1. Interview owners/managers about current menu and customer-information workflows.
2. Observe how customers currently find menus and business information.
3. Test willingness to use QR menus and willingness to pay for setup or ongoing service.
4. Record objections: connectivity, phone capability, trust, language, payment, staff training and content maintenance.
5. Compare alternatives: printed menus, social pages, messaging apps, generic website builders and competing QR-menu providers.
6. Maintain a dated evidence log with source, sample size, findings and confidence.

### Initial pilot
Target a small, manageable group of Jimma businesses (initial planning range: 5–10). Recruit across more than one business type, but do not promise features that are not implemented. Pilot success must be measured by actual published menus, scans, owner updates, continued use and payment—not registrations alone.

## 4. Product strategy and scope

### Product layers
1. **Public AMAL website:** company information, product explanation, pricing, onboarding and support.
2. **Customer experience:** public business pages, menus, discovery and future customer interactions.
3. **Business workspace:** owner and manager tools for authorized business operations.
4. **Staff workspace:** limited task access based on role and assignment.
5. **Platform administration:** support, business governance, subscriptions, risk and system operations.
6. **Corporate ownership and management:** organization-level oversight, governance and portfolio reporting.

### First commercial release — Digital Menu + QR
Must include:
- Business registration and secure owner access.
- Business profile and public slug.
- Menu categories and products with prices, descriptions and availability.
- Publish/unpublish controls.
- Public mobile menu at `amal.et/m/<business-slug>`.
- QR code encoding the canonical public URL, downloadable and printable.
- English-first content with the data model ready for Amharic and Afaan Oromo.
- Mobile-responsive, low-data public experience.
- Tenant-scoped access enforced by the backend and database.
- Basic usage/scan measurement only after privacy-safe implementation.
- Clear support and onboarding process.

First-release exclusions unless separately approved:
- Customer checkout and payment collection by AMAL.
- Automated delivery dispatch.
- Full reservations or ordering.
- Complex inventory, payroll or accounting.
- AI agents that can modify business records.
- Public social feed, direct messaging or video calls.

### Future platform modules
- Hotel registration and management
- Restaurant registration and management
- Customer management and CRM
- Merchant and marketplace
- Products, services and global/tenant categories
- Orders, sales and reservations
- Payments, subscriptions and finance
- Employee, branch and role management
- Delivery and logistics
- Reports, analytics and dashboards
- Messaging, notifications and media
- AI assistants and automation
- Integrations and partner services

Future modules enter delivery only after requirements, customer demand, business value, security impact, operational cost and dependencies are assessed.

## 5. User roles and workspace model

The product design must support distinct workspaces rather than one dashboard that exposes every function to every user.

Planned role families:
- AMAL Platform Administrator
- Corporate Owner / Super Admin
- General Manager
- Hotel Owner, Hotel Manager and Hotel Staff
- Restaurant Owner, Restaurant Manager and Restaurant Staff
- Customer
- Marketplace Merchant / Seller and Merchant Staff
- Delivery Manager and Delivery Agent
- Customer Support Agent
- Finance Officer
- Sales Manager / Sales Agent

Access is granted by server-side authorization and scoped to the relevant platform, organization, business, branch, record or assignment. Hiding a menu item in the frontend is not an authorization control. Support access and sensitive administrative actions require explicit approval, least privilege and audit records.

## 6. Business model and commercial rules

### Value proposition
AMAL gives a business a maintained digital presence and a path to progressively adopt more customer-growth and operating capabilities without requiring a custom software project.

### Subscription architecture
The current strategic tier positioning is:
- **Standard — Digital Business Presence:** entry-level digital presence with defined usage and feature limits; planned as free forever under the latest approved strategy.
- **Premium — Customer Growth and Sales:** paid capabilities for customer engagement, growth and sales workflows.
- **Premium++ — Complete Business Operating System:** advanced operational modules and broader management capabilities.

Exact feature entitlements, numerical limits, billing periods, prices, taxes and discounts remain to be validated. Do not invent or publish prices before founder approval and market testing. Standard's free-forever status must be reflected consistently in pricing, product entitlements and documentation; any change requires a recorded founder decision.

### Revenue streams to validate
- Premium and Premium++ subscriptions
- Optional onboarding, setup, menu digitization and content services
- Approved add-on modules
- Later, marketplace or partner fees only after legal, operational and unit-economics review

### Payments policy
- AMAL does not initially receive, hold or process customer order funds.
- Customers pay businesses directly through business-provided Ethiopian methods, which may include Telebirr, CBE Birr and other Ethiopian banks.
- Manual bank verification is for AMAL subscription upgrades only. A screenshot is not proof of payment and must never automatically activate a paid plan.
- Payment-verification support may have a per-business free daily quota, resetting at midnight Africa/Addis_Ababa; paid over-quota pricing and exact limits remain undecided.
- Any future payment-processing model requires legal, financial, risk and technical review.

### Unit economics and financial model
Before pricing is finalized, calculate:
- Direct onboarding and support time per business
- Hosting, database, storage, email, domain and monitoring costs
- Payment verification and customer acquisition costs
- Gross margin by plan and customer segment
- Churn, retention, expansion and lifetime value assumptions
- Break-even customer count and cash runway

Keep assumptions separate from observed figures. Review monthly after launch.

## 7. Brand, design and accessibility

### Brand system
- Forest: `#08261B`
- Pine: `#0F3D2E`
- Emerald: `#15803D`
- Mint: `#22C55E`
- Gold: `#F5B82E`
- Warm off-white: `#FAF9F5`
- Dark internal surface: `#0B2D20`
- Typography: Plus Jakarta Sans and Noto Sans Ethiopic

### Experience principles
- Mobile-first and usable on common Android devices.
- Low-bandwidth mode and optimized image delivery.
- English, Amharic and Afaan Oromo language support planned.
- ETB formatting and Ethiopian business payment terminology.
- Clear distinction between live, beta, planned and unavailable features.
- Accessible contrast, keyboard support where relevant, readable typography and touch targets.
- Role-appropriate dashboards: operational actions first, then relevant KPIs, charts, tables and activity.
- Customer screens remain simple and fast; owner screens prioritize business tasks; admin screens prioritize oversight and controlled action.

## 8. Technology and information architecture

### Current repository reality
The active repository is `ellatf18-arch/Amal.tenant.-et`. The inspected architecture includes:
- Android client built with Kotlin and Jetpack Compose.
- TypeScript/Fastify backend.
- PostgreSQL schema and SQL migrations.
- Static customer web-menu and lightweight web-owner portal.
- OpenAPI contract and GitHub Actions CI.

Do not describe the repository as a React/Vite project. Do not replace its architecture without a documented technical case and approved migration plan.

### Target architecture principles
- PostgreSQL is the authoritative platform data store.
- Backend APIs enforce identity, role permissions, tenant membership and business rules.
- Row-level security provides a database enforcement layer, not a substitute for API authorization.
- Android local storage is a cache/offline capability, not the authorization authority.
- Public endpoints return only intentionally public published data.
- Provider identities map to stable AMAL user identities through a verified, auditable server-side process.
- Secrets remain server-side; runtime database roles are least-privileged.
- Migrations are versioned, reproducible, non-destructive by default and tested on disposable PostgreSQL before validation use.
- Integrations are modular, observable and failure-tolerant.
- Backups, restore tests, monitoring, structured logs and incident response are designed before commercial scale.

### Database and Neon safety
Two AMAL-related Neon project histories have been observed, and the authoritative non-production project/branch has not been confirmed. An inspected validation branch contained existing tables with an empty migration ledger. Other inspected branches had schema-generation mismatches. Therefore:
- No migration or schema write may be run against an uncertain branch.
- No production database mutation or deployment is authorized by this blueprint.
- Reconcile repository migration history, live schema, grants, RLS and runtime queries before selecting a target.
- Never use a privileged database-owner role as the application runtime.
- Preserve existing data; destructive cleanup must be separated into explicit, reviewed data repair procedures.

## 9. Company and operating model

### Founder and lean team
Initial responsibilities:
- Founder / General Manager: strategy, partnerships, budget, approvals and performance.
- Product Manager: requirements, prioritization, customer feedback and release acceptance.
- Sales & Marketing Manager: acquisition strategy, campaign execution and pipeline.
- Sales Team: field visits, demonstrations, onboarding coordination and follow-up.
- Customer Success / Support: training, issue handling, retention and knowledge base.
- Technology / Engineering: product delivery, infrastructure, security and reliability.
- Finance / Administration: bookkeeping, subscription reconciliation, procurement and compliance.

Roles may initially be combined. Hire against demonstrated workload and revenue capacity rather than an assumed large headcount.

### Core operating processes
1. Lead capture and qualification.
2. Business discovery and needs assessment.
3. Product demonstration and offer.
4. Business verification and onboarding.
5. Menu content collection and digitization.
6. QR delivery and scan test.
7. Owner training and handover.
8. Support, feedback and issue resolution.
9. Subscription review and renewal.
10. Retention, referrals and expansion.

### Customer support standards
Define channels, response targets, escalation severity, issue ownership, business-hours coverage, incident communication and a searchable help centre before scaling the pilot.

### Governance
Maintain decision records, access reviews, finance records, customer consent/privacy practices, vendor register, incident log, release approvals and an operational risk register.

## 10. Sales and marketing strategy

### Initial acquisition
- Direct field visits to target businesses in Jimma.
- Live demonstrations using a real sample menu and QR scan.
- Referral programme after service quality is proven.
- WhatsApp-ready business collateral and support.
- Local social media content demonstrating owner updates and customer scan experience.
- Partnerships with business associations, suppliers, training institutions and local digital service providers where mutually beneficial.

### Sales funnel
Lead → qualified prospect → discovery → demo → proposal/plan selection → onboarding → published menu → active usage → renewal/referral.

Track conversion at every step. Avoid measuring success by social followers or app downloads alone.

### Sales assets
- One-page AMAL product explanation
- Demo business menu
- QR sample and print-ready card
- Pricing and plan comparison once approved
- Onboarding checklist
- Owner training guide
- Support and contact information
- Pilot feedback form

## 11. Twelve-stage delivery programme

### Stage 1 — Vision, research and business strategy
**Work:** validate customer problems, segments, competitors, market entry, value proposition, legal/company requirements, risks and strategic outcomes.  
**Deliverables:** business strategy, market evidence log, customer personas, competitor matrix, strategic assumptions register.  
**Exit:** founder approves target customer, first offer, pilot approach and success metrics.

### Stage 2 — Product definition and requirements
**Work:** map journeys, roles, permissions, modules, functional/non-functional requirements, data classifications and MVP boundaries.  
**Deliverables:** master PRD, role/permission matrix, user journeys, module catalogue, acceptance criteria.  
**Exit:** MVP and future scope are unambiguous and testable.

### Stage 3 — Business model and financial planning
**Work:** test tier positioning, pricing, costs, unit economics, cash needs, onboarding economics and revenue forecasts.  
**Deliverables:** commercial plan, plan entitlement matrix, financial model, sales targets and budget.  
**Exit:** founder approves commercial terms and affordability assumptions.

### Stage 4 — Product design and UX
**Work:** brand system, responsive navigation, public site, customer menu, owner portal, staff and admin dashboards, language and low-data design.  
**Deliverables:** design system, page inventory, role-dashboard specifications, prototypes and accessibility checklist.  
**Exit:** priority workflows approved before implementation.

### Stage 5 — Architecture and infrastructure
**Work:** identity, tenant model, APIs, database, RLS, hosting, storage, email, observability, backup, security and integration boundaries.  
**Deliverables:** architecture decision records, threat model, schema baseline, API contracts, infrastructure cost plan.  
**Exit:** non-production architecture is reproducible and security-reviewed.

### Stage 6 — Core platform
**Work:** account lifecycle, business creation, membership, role/permission enforcement, profiles, shared navigation, audit trail and workspace selection.  
**Deliverables:** working identity and tenant foundation with automated tests.  
**Exit:** critical authorization and cross-tenant tests pass.

### Stage 7 — Business modules
**Work:** commercial menu/QR vertical slice first; then categories, products, hotel and restaurant operations, branches, employees and other modules in demand order.  
**Deliverables:** connected modules with persisted data, real workflows and documentation.  
**Exit:** each module meets its acceptance criteria and is not merely a mock screen.

### Stage 8 — Intelligence and integrations
**Work:** maps, messaging, notifications, media, analytics, AI and automation with least privilege, cost controls and human oversight.  
**Deliverables:** integration register, API adapters, monitoring and failure/retry policy.  
**Exit:** integrations are tested, permission-safe and operationally supportable.

### Stage 9 — Quality, security and reliability
**Work:** unit, integration, PostgreSQL/RLS, browser, Android, accessibility, performance, load, dependency and security testing; backup/restore and incident exercises.  
**Deliverables:** release candidate, defect register, security report and test evidence.  
**Exit:** no unresolved critical/high release blockers; explicit risk acceptance for remaining issues.

### Stage 10 — Pilot and commercial launch
**Work:** onboard selected Jimma businesses, digitize menus, deploy public pages, test QR scans on real devices/networks, train owners, collect feedback and measure paid conversion.  
**Deliverables:** pilot report, case studies with consent, support playbook and launch decision.  
**Exit:** real businesses can use the product reliably and commercial value is evidenced.

### Stage 11 — Company operations and growth
**Work:** repeatable sales, customer success, support, finance, recruitment, marketing, partner management, product analytics and retention.  
**Deliverables:** operating handbook, monthly KPI dashboard, hiring triggers, customer lifecycle and cash plan.  
**Exit:** acquisition, onboarding, support and revenue processes are repeatable.

### Stage 12 — National and international expansion
**Work:** expand across Ethiopia, validate new sectors, localization, currency/tax needs, local payment integrations, partnerships, legal requirements, service reliability and regional support.  
**Deliverables:** market-entry scorecards, localization plan, compliance matrix, partner strategy and expansion budget.  
**Exit:** each new market passes a readiness review before launch.

## 12. Key performance indicators

### Product and reliability
- Published active businesses
- Menu update success and time to publish
- QR scan-to-menu success rate
- Public menu load time on mobile networks
- Availability and error rate
- Support tickets per active business
- Critical security and tenant-isolation defects

### Commercial
- Qualified leads and demos
- Demo-to-onboarding conversion
- Onboarding completion time
- Active businesses and paid conversion
- Monthly recurring revenue and average revenue per paying business
- Renewal, churn and expansion
- Customer acquisition cost and gross margin

### Customer value
- Owner-reported time saved updating menus
- Menu accuracy and freshness
- Customer scan engagement
- Business satisfaction and referrals
- Retention by segment

Set numeric targets after baseline research and pilot data; do not invent targets as if they were validated.

## 13. Risk register and controls

| Risk | Control |
|---|---|
| Building too much before revenue | Protect MVP scope and stage-gate future modules |
| Weak willingness to pay | Interview, pilot, test offers and measure paid conversion |
| Tenant data leakage | Server-side authorization, RLS, adversarial isolation tests and audit |
| Database lineage mismatch | Reconcile schema before migrations; use disposable validation |
| Authentication integration errors | Verify provider tokens and map identities server-side |
| Connectivity and device constraints | Low-data design and real-device testing |
| Uncontrolled infrastructure costs | Budget alerts, usage monitoring and staged provisioning |
| Inaccurate menu content | Owner approval, timestamps and easy update workflow |
| Support overload | Clear support process, self-service guidance and hiring triggers |
| Payment disputes or fraud | Manual human review, reconciliation and no screenshot auto-activation |
| Premature geographic expansion | Market-entry evidence and readiness gate |

## 14. Project governance and execution rules

Every work item must have:
- Unique ID and accountable owner
- Customer/business outcome
- Current state and evidence
- Scope and explicit exclusions
- Dependencies and affected modules
- Security, privacy, data and cost impact
- Acceptance criteria
- Test plan and actual result
- Status, blocker and next action

Allowed statuses: NOT STARTED, INVESTIGATING, PLANNED, IN PROGRESS, BLOCKED, TESTING, PASS, FAIL, NOT VERIFIED, COMPLETE.

A task is COMPLETE only when its acceptance criteria pass and evidence is recorded. A screen, mock, API contract or successful compile alone does not prove a feature is commercially complete.

Change control:
- Preserve existing work and architecture unless evidence justifies change.
- Use small, reviewable branches and commits.
- No secrets in source control or chat.
- No destructive migration without backup, reconciliation, row-count checks and explicit approval.
- No production data, DNS, paid provisioning or deployment changes without explicit approval.
- Keep future features visibly marked FUTURE until implemented and tested.

## 15. Initial project baseline and work status

The following is a starting inventory based on repository documentation and connected project investigations dated 2026-12-17. It is not a fresh full source-code re-audit.

| Area | Evidence/status | Current classification |
|---|---|---|
| Brand and broad vision | Established AMAL positioning and long-term platform concept | DEFINED |
| Revenue-first MVP | Digital Menu + QR for Jimma; public mobile menu and canonical QR path | DEFINED; implementation partly present |
| Android client | Kotlin/Jetpack Compose, local Room-backed domain flows and demo data | EXISTS; not fully integrated with backend |
| Backend | TypeScript/Fastify, auth and selected business/public-menu endpoints | PARTLY IMPLEMENTED |
| Public menu | Static mobile web client with API adapter and localization handling | EXISTS; browser/live end-to-end validation pending |
| Owner portal | Lightweight static web-owner workspace for registration, categories, products, publish and QR | EXISTS; further workflows and live validation pending |
| Database | PostgreSQL migrations and security tests; Neon schema lineage unresolved | PARTLY VALIDATED; migration target blocked |
| Authentication | Existing AMAL auth; Neon Managed Better Auth provisioned on validation branch but not integrated | INCOMPLETE |
| Tenant security | RLS and PostgreSQL CI smoke tests exist; more route/table and live Neon tests required | PARTLY VALIDATED |
| Hotel/restaurant and other modules | UI/domain concepts exist; complete connected workflows not established | FUTURE/PARTIAL |
| Commercial pricing and unit economics | Tier positioning exists; exact entitlements/prices/cost model need validation | IN PROGRESS |
| Sales/support/finance operations | Lean team and acquisition approach defined; operating handbook and live process not established | PLANNED |
| Pilot and public launch | No verified commercial pilot or production launch evidence in this inventory | NOT STARTED / NOT VERIFIED |
| National/global expansion | Strategic ambition defined; market-entry evidence not yet established | FUTURE |

### Repository and release facts
- Active repository: `ellatf18-arch/Amal.tenant.-et`.
- Existing working feature branch: `feature/amal-staging-ci-security-audit`.
- Existing technical planning branch: `pl5/working-plan`.
- Existing technical working plan: `docs/PL5_MASTER_WORKING_PLAN.md`.
- Existing implementation audit: `docs/AMAL_PLATFORM_IMPLEMENTATION_AUDIT.md`.
- Existing Neon auth status: `docs/NEON_MANAGED_AUTH_STATUS.md`.
- PR #1 is documented as open, draft and unmerged in the prior project inventory; re-check live status before any release action.
- Prior CI runs passed specific migration and PostgreSQL security suites, but the latest commit and all release gates must be re-verified before claiming current readiness.
- No production deployment is approved by this blueprint.

## 16. Immediate execution backlog

| ID | Work item | Priority | Status | Exit evidence |
|---|---|---:|---|---|
| AMAL-001 | Reconcile existing strategy, decisions and documents into one source of truth | Critical | IN PROGRESS | Decision register and cross-document consistency review |
| AMAL-002 | Complete market discovery plan and interview script for Jimma businesses | High | PLANNED | Segment questions, evidence log and pilot recruitment criteria |
| AMAL-003 | Define MVP PRD and acceptance criteria against current implementation | Critical | PLANNED | Traceable requirements-to-code/test matrix |
| AMAL-004 | Build plan entitlement and unit-economics model | High | PLANNED | Cost assumptions and founder-approved plan matrix |
| AMAL-005 | Complete role/workspace and authorization matrix | High | PLANNED | Role × resource × action matrix |
| AMAL-006 | Reconcile current repository, PR, CI and technical work plan | Critical | INVESTIGATING | Verified branch/commit/PR/test inventory |
| AMAL-007 | Resolve authoritative non-production Neon target and schema lineage | Critical | BLOCKED | Founder-designated target plus safe schema reconciliation |
| AMAL-008 | Complete real-device/browser QR-to-menu validation | High | BLOCKED by hosting/API validation | Recorded test evidence on real devices |
| AMAL-009 | Prepare Jimma pilot onboarding and support operations | High | PLANNED | Pilot playbook and recruited pilot businesses |
| AMAL-010 | Define launch gate and production approval checklist | High | PLANNED | Signed acceptance and explicit founder approval |

## 17. First execution cycle

The first cycle is deliberately a **consolidation and evidence cycle**, not a new feature-building sprint.

1. Preserve the existing technical plan and implementation audit.
2. Compare all current strategy, PRD, architecture, commercial and decision documents.
3. Resolve contradictions and record the latest approved decision with date and source.
4. Build a traceability matrix: business outcome → requirement → existing code → API/database → tests → remaining gap.
5. Validate the current branch/commit/PR/CI state before selecting code tasks.
6. Produce the Jimma market interview and pilot-recruitment materials.
7. Only then select the smallest high-value implementation sprint.

**First cycle exit:** one consistent AMAL strategy, an evidence-based implementation map, a ranked backlog and no unresolved ambiguity about what is in the first commercial release.

---

## Appendix A — Founder decisions that must remain visible

- AMAL's broad platform vision remains intact; Digital Menu + QR is the first commercial wedge, not the final product.
- The public QR menu must work in a mobile browser without app installation or customer account.
- AMAL does not initially hold or process customer order payments.
- Subscription payment screenshots do not automatically activate plans.
- Standard is positioned as free forever under the latest approved strategy; Premium and Premium++ provide paid expansion. Exact pricing and limits remain TBD.
- Initial market is Jimma, with Ethiopia and global expansion as later stages.
- Product and infrastructure decisions must protect tenant privacy and data isolation.
- No production deployment or destructive database change without explicit approval.

## Appendix B — Decision log template

| Decision ID | Topic | Decision | Rationale/evidence | Owner | Date | Review trigger |
|---|---|---|---|---|---|---|
| DEC-001 | First commercial product | Digital Menu + QR | Revenue-first entry into Jimma | Founder | Approved previously; date to reconcile | Pilot evidence |
| DEC-002 | Customer payments | Direct to business | AMAL does not hold customer funds initially | Founder | Approved previously; date to reconcile | Legal/business model change |
| DEC-003 | Subscription positioning | Standard free forever; Premium and Premium++ paid | Latest approved tier positioning | Founder | Approved previously; date to reconcile | Founder decision |
| DEC-004 | Production changes | Explicit approval required | Protect customer data and service continuity | Founder | Ongoing | Any production release |


## 18. Stage 1 market research — initial desk-research update (2026-12-17)

### 18.1 Competitive landscape observed online

Initial web research identified several providers publicly marketing QR/digital-menu products to Ethiopian food and hospitality businesses. This confirms that QR menus are an existing category, not an uncontested invention.

| Provider | Publicly described offer | Strategic implication for AMAL |
|---|---|---|
| [Addis QR](https://addisqr.com/) | QR menu creation, bilingual menu, templates, annual Bronze–Platinum plans; public pricing shown from ETB 2,870/year | Competes directly on QR menu and localization; compare setup experience, support and plan limits |
| [QR Menu ET](https://qrmenu.et/) | QR-only and printed-stand options; public annual prices shown from ETB 1,999 | Printed QR materials and low-friction entry offers are visible market expectations |
| [Pharez Menu](https://pharezmenu.et/) | Digital menu, menu digitization, print services, multi-language display and optional table ordering | Service-assisted onboarding and print design are part of the competitive offer |
| [EthioDigitalMenu](https://ethiodigitalmenu.com/) | Menu dashboard, Amharic/Afaan Oromoo/English and other languages, low-data claims, menu import and tiered plans | Regional language, low-bandwidth performance and assisted menu entry are differentiators to evaluate |
| [Kimem](https://kimem.app/guides/qr-code-menu-ethiopia) | Public guide describes a free menu plan and paid ordering features | A free entry tier is already represented in the market; AMAL's Standard limits and upgrade value must be clear |
| [Lemat](https://lemat.aemrotech.com/features/qr-digital-menu) | QR menu as part of broader restaurant-management software | The path from digital menu into operations is already a competitive direction |
| [Menu.et](https://menu.et/) | Digital QR menus, multilingual presentation and online-ordering claims | The category contains multiple providers and feature sets; differentiation cannot rely on QR alone |

**Evidence limitation:** these are provider-published claims and prices observed online on the research date. They do not establish independent product quality, active customer counts, market share, actual transaction prices or presence in Jimma. All price references are competitor observations, not AMAL pricing recommendations.

### 18.2 Initial Jimma prospect universe

Local business listings surfaced examples across the target categories, including:
- Coffee: Kalid Coffee and Kalid Coffee 2nd Branch.
- Restaurant / traditional food: Kts Kitchen, ሸዋ ሆቴል restaurant and Betahu Kitfo.
- Fast food / café: Kin Burger Jimma and Green House Pizza Burger and Juice.
- Hotel: Haile Resort Jimma, Central Jimma Hotel, Wema Hotel and Spa, Jimma Palace Hotel and Dololo International Hotel.
- Café: Jimma Science Cafe.

These are **prospect-research examples only**, not confirmed pilot customers. Directory records can be incomplete or stale. Before outreach, verify business identity, contact details, decision-maker, operating status, existing digital menu, willingness to participate and permission to use the business name in any demonstration or case study.

### 18.3 Initial strategic hypotheses to test

1. Owners may value a service that digitizes their existing paper menu and helps publish it, rather than requiring them to enter everything alone.
2. Jimma-based onboarding and responsive local support may differentiate AMAL from providers whose public positioning is concentrated in Addis Ababa.
3. Amharic and Afaan Oromoo support, accurate ETB display and low-data performance may matter to local businesses and customers.
4. A stable QR code that does not change when the owner edits the menu is a simple, demonstrable benefit.
5. Free Standard can reduce adoption friction, but its limits and support cost must be tightly controlled; Premium must offer a clearly measurable business benefit.
6. The first pilot should focus on view-only menus and QR reliability. Ordering, payment collection, delivery and complex operations should not be added merely to match competitors.

These are hypotheses, not validated customer findings.

### 18.4 Customer discovery interview guide

Ask owners/managers:
1. How do customers currently see your menu, prices and available items?
2. How often do prices, dishes or availability change?
3. What does it cost—in money and staff time—to update or reprint menus?
4. Do customers ask for a menu through WhatsApp, Facebook, Telegram or phone calls?
5. Have you used a QR menu or website before? What worked and what failed?
6. What concerns would prevent you from putting your menu online?
7. Would you prefer AMAL to digitize your existing menu, or would you update it yourself?
8. Which languages should customers be able to use?
9. What phone, internet and staff constraints should the service accommodate?
10. What would make you continue using the service after the first month?
11. Which features would justify paying for an upgrade?
12. Who approves the purchase and what evidence would they need?

Do not lead respondents by promising that AMAL already supports ordering, payments or other future modules.

### 18.5 Research evidence log template

For each interview, record date, business type, respondent role, consent, current workflow, pain points, existing alternatives, willingness-to-pay evidence, objections, requested languages, connectivity constraints, follow-up action and confidence level. Separate direct quotations/observations from the researcher's interpretation.

### 18.6 Stage 1 decision gate

Do not finalize AMAL pricing or claim product-market fit from desk research. First complete owner interviews across restaurants, cafés, hotels and fast-food businesses; observe at least a few real menu-update workflows; test the QR experience with real phones and connectivity; and recruit pilot businesses with explicit consent.

**Stage 1 remains IN PROGRESS.** The next evidence milestone is a documented set of local interviews and a pilot shortlist, followed by an approved first-release offer and measurable pilot targets.


## 19. Stage 1 execution pack — Jimma discovery and pilot (2026-12-17)

### 19.1 What the available local evidence says

Recent public directories show that Jimma has a meaningful hospitality prospect pool, but directory counts differ materially:
- A 2026 directory listing reports 169 businesses across 54 categories, including 23 hotels, 9 restaurants and 5 bakeries/pastry shops. [Wepeko Jimma directory](https://wepeko.com/et/jimma)
- Another directory reports 294 businesses in and around Jimma, with 37 hotels/places to stay and only one listing in its restaurant/café category. [YetAfrica Jimma directory](https://yetafrica.com/businesses/ethiopia/jimma?lang=en)
- A 2026 coffee directory lists 41 cafés/coffee venues, while its listing quality and coverage are not independently verified. [WorldCafeMap Jimma](https://worldcafemap.com/en/ethiopia/jimma)
- A peer-reviewed study published in 2025 reports that the Jimma City Cultural and Tourism Bureau had registered approximately 250 food establishments, broken down as 66 hotels, 79 bars/restaurants, 50 café/restaurants and 55 snack houses. This is a cited administrative figure in the study, not a verified current AMAL addressable-market count. [PLOS ONE study](https://pmc.ncbi.nlm.nih.gov/articles/PMC12121743/)
- A separate study referring to 2021–2022 municipal health-office records reports 514 food establishments across several categories. This is older and uses a different scope, so it must not be compared directly with the later 250 figure. [Jimma University repository study](https://repository.ju.edu.et/bitstream/handle/123456789/7831/final%20Thesis%20document%20%28Je%291%20editedd.pdf?sequence=1)

**Interpretation:** there is enough evidence to justify a local discovery programme, but not enough to calculate a precise current market size or market share. Build AMAL's own verified prospect database during field research.

### 19.2 Initial prospect shortlist

The following is an outreach research list, not a claim of customer interest or consent. Verify each business and ask for the owner/manager before any commercial pitch.

| Prospect | Segment | Why interview it |
|---|---|---|
| Kalid Coffee — Merkato | Coffee house | Beverage/snack menu; listed multiple branch presence |
| Kalid Coffee 2nd Branch | Coffee house / branch | Test branch-specific menus and centralized updates |
| Kts Kitchen | Restaurant | Test a standard restaurant menu workflow |
| Kin Burger Jimma | Fast food / café | Test product variants, combos and availability |
| Green House Pizza Burger and Juice | Mixed fast food | Test broad menu categories and frequent changes |
| Betahu Kitfo | Traditional restaurant | Test local dishes and language/description needs |
| ሸዋ ሆቴል | Traditional restaurant | Test a traditional menu and familiar local workflow |
| Jimma Science Cafe | Café / restaurant | Test mixed food and drink categories |
| Haile Resort Jimma | Hotel / resort | Test food-and-beverage menu needs in a hotel setting |
| Central Jimma Hotel | Hotel | Test restaurant and hospitality sub-business needs |
| Wema Hotel and Spa | Hotel | Test hotel restaurant/menu use case |
| Dololo International Hotel | Hotel | Test hotel food-service menu needs |

Directory/listing sources for discovery include [WorldCafeMap](https://worldcafemap.com/en/ethiopia/jimma), [Wepeko restaurants](https://wepeko.com/et/jimma/restaurants), [Awaqi Jimma](https://www.awaqi-ethiopia.com/jimma) and [Baoobab Jimma](https://baoobab.com/jimma). Listing data can be stale or duplicated; validate before using it.

### 19.3 Prospect selection scorecard

Score each candidate from 0 to 2 for each criterion:
- Menu complexity suitable for QR (0 = unsuitable, 2 = clear fit)
- Frequency of menu/price changes (0 = rare/no pain, 2 = frequent pain)
- Owner/manager accessibility (0 = unknown/unavailable, 2 = decision-maker reached)
- Willingness to test (0 = declined, 2 = explicitly interested)
- Content readiness (0 = no usable menu/material, 2 = menu/photos/prices available)
- Operational readiness (0 = no staff/process owner, 2 = named person can maintain menu)
- Strategic learning value (0 = duplicates existing sample, 2 = adds a valuable segment/branch case)

Maximum score: 14. This is a prioritization aid, not an automated acceptance decision. Any business must still consent, be verified and understand the pilot scope. Select a balanced group rather than only the highest scores.

### 19.4 Interview process and script

**Opening statement:**  
"We are researching a simple digital menu and QR service for businesses in Jimma. We are not asking you to buy anything during this interview. We would like to understand how you currently show menus and update prices, what is difficult, and whether a pilot would be useful. May I take notes?"

**Questions:**
1. Who is responsible for the menu and price updates?
2. How do customers currently see the menu?
3. How often do items, prices or availability change?
4. What happens when a printed menu becomes outdated?
5. How do customers ask for menus before visiting or ordering?
6. Have you tried QR menus or a website? What happened?
7. What problems do staff face when explaining menu items or prices?
8. Which languages should the menu support?
9. How reliable is mobile internet and Wi-Fi in the business?
10. Would you prefer AMAL to digitize the menu or train your staff to update it?
11. What would make this service worth continuing to use?
12. What concerns would stop you from using it?
13. Who approves a purchase or subscription?
14. Would you consider a time-limited pilot with clear terms and no unapproved public use of your business name or photos?

**Close:** confirm the next step, preferred contact method, consent boundaries and whether a follow-up demonstration is welcome. Do not imply the business has agreed to participate until it explicitly does.

### 19.5 Field visit procedure

1. Prepare a working demo menu and QR on at least two Android phones.
2. Visit at a non-peak time; ask permission before speaking with the owner/manager.
3. Explain the view-only MVP accurately; do not promise ordering, payment processing or delivery.
4. Ask discovery questions before demonstrating.
5. Demonstrate scan → public menu → categories/items → update by owner → same QR still works.
6. Ask the owner to try the QR on their own phone and network.
7. Record objections and evidence immediately after the visit.
8. Ask permission before collecting menu photos, logos, contact details or business media.
9. Schedule a follow-up only when invited.
10. Update prospect status: NEW, CONTACTED, INTERVIEWED, DEMO_REQUESTED, PILOT_CANDIDATE, PILOT_ACCEPTED, DECLINED, FOLLOW_UP.

### 19.6 Pilot recruitment rules

Initial target: 5–10 businesses, subject to product readiness and founder capacity. A balanced first cohort could include:
- 2 coffee houses/cafés
- 2 restaurants, including a traditional-food business if willing
- 1 fast-food or mixed-menu business
- 1 hotel food-service use case only if the simpler restaurant/café workflows are stable

Do not force the cohort to reach 10 if qualified businesses are not ready. A smaller, well-supported pilot is better than a larger failed launch.

Pilot agreement must define:
- Pilot duration and whether it is free or paid (founder decision required)
- What is included and excluded
- Menu data ownership and responsibility for accuracy
- Who can edit and approve content
- Data/privacy and public-display consent
- Support channel and hours
- QR print/placement responsibilities
- Feedback schedule
- Exit/export process
- Permission for case studies, logos and testimonials (separate opt-in)

### 19.7 Pilot onboarding checklist

For each accepted business:
- Verify business name and authorized owner/manager.
- Record approved public name, address/contact fields and opening hours.
- Collect menu categories, item names, descriptions, prices, photos and availability.
- Confirm spelling, language and price accuracy with the business owner.
- Create tenant workspace and least-privileged membership.
- Configure public slug and verify it is unique.
- Publish only owner-approved content.
- Generate QR using the canonical public URL.
- Scan QR from at least two different phones and one mobile-data connection.
- Test menu load, images, language display, unavailable items and unknown slug handling.
- Provide print-ready QR and owner instructions.
- Train the owner or designated staff member to update the menu.
- Record acceptance, support contact and next review date.

### 19.8 Pilot success measures and exit gate

Track baseline and weekly results:
- Number of accepted businesses and published menus
- Percentage completing onboarding without engineering intervention
- QR scan success rate across tested devices/networks
- Public menu load time and error rate
- Menu update completion time
- Number of owner-initiated updates
- Support requests per business
- Owner-reported usefulness and willingness to continue
- Actual paid conversion/renewal only when a paid offer has been approved and presented

Do not invent target percentages before a baseline. Set numeric targets after initial technical tests and first interviews.

**Pilot exit gate:** no unresolved critical/high security or tenant-isolation defects; no QR routing failures in the agreed test matrix; owners can independently perform the promised update workflow; support process is staffed; feedback is documented; and founder explicitly approves public commercial launch.

### 19.9 Research ethics and privacy

- Obtain consent before recording interviews, collecting personal contact details or photographing people/property.
- Collect only business information needed for research and onboarding.
- Do not publish a prospect's name, logo, menu or testimonial without permission.
- Do not infer that a directory listing means the business is interested in AMAL.
- Keep research notes access-controlled and define retention/deletion practices.
- Use anonymized summaries for internal product decisions where identity is not needed.

### 19.10 Stage 1 next actions

| ID | Action | Owner | Priority | Status |
|---|---|---|---|---|
| DISC-01 | Review and approve interview guide | Founder | Critical | READY FOR REVIEW |
| DISC-02 | Verify 12 prospect records and decision-maker contacts | Founder / Sales | High | NOT STARTED |
| DISC-03 | Conduct first 5 owner interviews | Founder / Sales | Critical | NOT STARTED |
| DISC-04 | Record findings and score prospects | Product / Sales | High | NOT STARTED |
| DISC-05 | Recruit initial pilot cohort with explicit consent | Founder / Sales | High | NOT STARTED |
| DISC-06 | Agree pilot duration, support and commercial terms | Founder | Critical | NOT STARTED |
| DISC-07 | Validate QR-to-menu journey on real phones/networks | Engineering / QA | Critical | NOT VERIFIED |
| DISC-08 | Review MVP scope against interview evidence | Product | High | NOT STARTED |

**Stage 1 status remains IN PROGRESS.** The research pack is prepared; no customer interviews, outreach or pilot commitments have been represented as completed.
