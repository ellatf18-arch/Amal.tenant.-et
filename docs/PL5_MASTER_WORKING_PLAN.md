# AMAL PL5 — Master Working Plan

**Status:** Active planning baseline  
**Repository:** ellatf18-arch/Amal.tenant.-et  
**Baseline branch:** feature/amal-staging-ci-security-audit  
**Baseline commit:** 267f5fcd6a367ba53155e374c71808774aa64470  
**Commercial first release:** Digital Menu + QR for Jimma businesses  
**Long-term product:** Multi-tenant business and hospitality operating platform

## 1. Purpose
This document defines how AMAL work is selected, executed, tested, reviewed, recorded and released. PL5 is the long-term product target, not permission to build every module at once or replace the current architecture.

## 2. Product priorities
1. Protect and stabilize the existing project.
2. Make Digital Menu + QR genuinely usable for Jimma businesses.
3. Establish secure identity, organization, business and tenant foundations.
4. Complete role-based workspaces and connected business operations.
5. Expand into marketplace, commerce, finance, delivery, communications, AI and automation.
6. Release only after evidence-based acceptance and founder approval.

The wider vision remains in scope. MVP boundaries must be explicit; future features must not be presented as live.

## 3. Working method
Every task follows this cycle:
1. Understand: inspect the requirement and current implementation.
2. Specify: define user outcome, scope, dependencies, affected files and acceptance criteria.
3. Design: define API, data, UI, authorization and migration impact.
4. Implement: make the smallest coherent change on an isolated development branch.
5. Test: run focused tests, regression tests and security checks.
6. Review: inspect the diff, failure modes, tenant boundaries and compatibility.
7. Record: update status, changelog, test evidence and known limitations.
8. Advance: start dependent work only when exit criteria pass.

A feature is not complete because a screen exists. Completion requires working behavior, server-side enforcement where relevant, tests and documentation.

## 4. Project responsibilities
- Founder/product owner: sets business priorities, confirms product decisions, validates pilot workflows and approves production release.
- AI technical partner: audits, plans, implements through connected tools where available, tests, reviews and reports evidence and limitations.
- External services/infrastructure: configured only with explicit access, credentials and approval.

## 5. Task statuses
NOT STARTED · INVESTIGATING · PLANNED · IN PROGRESS · BLOCKED · TESTING · PASS · FAIL · NOT VERIFIED · COMPLETE.

A task is COMPLETE only when acceptance criteria pass and evidence is recorded. Blockers remain visible.

## 6. Execution sequence

### Workstream 0 — Project control and baseline
Verify repository, branch, commit, open PRs and CI. Inventory application surfaces, backend modules, migrations, API contracts and documentation. Identify stale or contradictory decisions. Establish the development and release process.
**Exit:** verified project map and prioritized backlog.

### Workstream 1 — Database and runtime compatibility
Identify the authoritative non-production Neon project and branch. Compare live schema, migration history, constraints, roles, grants and RLS with repository migrations and runtime queries. Reconcile schema lineage before migrations. Validate least-privilege runtime access and rehearse backup/restore on a disposable environment.
**Exit:** reproducible non-production database baseline; no production changes.

### Workstream 2 — Identity and authentication
Preserve AMAL internal user identity and business memberships. Design provider identity mapping for Neon Managed Auth without email-only account linking. Verify JWT signatures, issuer, audience, expiry and verified-email policy. Map verified provider subjects to AMAL users server-side. Keep AMAL platform-admin authorization separate from identity-provider roles. Test signup, signin, verification, logout, session revocation and account linking.
**Exit:** tested authentication against the designated validation environment.

### Workstream 3 — Authorization and tenant isolation
Inventory roles, permissions and resource scopes. Enforce authorization in backend routes and database policies. Test cross-tenant denial, branch/organization scopes and privileged operations. Audit sensitive actions.
**Exit:** authorization matrix and automated isolation tests pass.

### Workstream 4 — Commercial Digital Menu + QR
Complete owner onboarding, workspace selection, profile, category/product CRUD, publishing and QR download. Complete public mobile menu, language selection, low-data behavior and error states. Validate real QR scan-to-menu flow on Android devices and browsers. Add image upload/storage only after storage, access and cost are approved. Validate pilot workflows with Jimma businesses.
**Exit:** pilot acceptance checklist passes; customer payment processing is not implied.

### Workstream 5 — Shared interface and role workspaces
Define reusable navigation, layout, design tokens, forms, tables and states. Implement role workspaces against actual APIs and permissions. Keep Android and web clients consistent with business rules. Test mobile, tablet, desktop, accessibility and low-bandwidth behavior.
**Exit:** every released workspace has connected, permission-checked workflows.

### Workstream 6 — Business operations and categories
Build global and tenant-managed category hierarchy. Implement business, branch and employee management. Add hotel and restaurant workflows incrementally. Connect products, services, inventory and operational reporting.
**Exit:** workflows persist to the authoritative database and pass role/tenant tests.

### Workstream 7 — Customer, marketplace and commerce
Implement business discovery, customer profiles, marketplace listings, seller workspaces, orders, reservations, bookings, reviews and customer communications.
**Exit:** each transaction has validated state transitions, ownership and audit history.

### Workstream 8 — Finance and integrations
Implement subscription lifecycle and manual AMAL subscription-payment review. Add business financial records and reconciliation. Integrate Ethiopian payment methods only under an approved design. AMAL does not hold customer order funds unless the business model and legal requirements are explicitly changed.
**Exit:** financial operations are auditable, reconciled and tested.

### Workstream 9 — Delivery, AI and automation
Implement delivery dispatch, agent assignments and status tracking. Add AI assistants with least-privilege data access and human oversight. Add automation with idempotency, audit logs, retries and failure handling.
**Exit:** workflows are reliable, observable and permission-safe.

### Workstream 10 — Platform governance and release
Complete platform administration, support access, analytics and audit review. Validate performance, reliability, monitoring, backup and recovery. Complete security and release reviews.
**Exit:** signed release checklist and explicit founder approval before production deployment.

## 7. Mandatory task record
Every task records: ID/title; user and business outcome; current behavior and evidence; scope/exclusions; dependencies; affected files, APIs and database objects; security/tenant impact; acceptance criteria; tests and results; risks/blockers; status; next action.

## 8. Change and release rules
- Work only in ellatf18-arch/Amal.tenant.-et; do not use the unrelated amal-platform repository.
- Do not replace working architecture without evidence and a decision.
- Prefer small, reviewable commits and isolated branches.
- Never run destructive migrations against customer data without a reviewed backup, reconciliation plan and explicit approval.
- Never commit secrets or request passwords in chat.
- Do not claim live integration based on mocks or disposable CI.
- No production database changes, paid provisioning, DNS changes or deployment without explicit approval.
- Keep the existing MVP pull request reviewable; do not merge it as a substitute for resolving release gates.

## 9. Initial baseline findings — 2026-12-17
- Active repository confirmed: ellatf18-arch/Amal.tenant.-et.
- Working baseline: feature/amal-staging-ci-security-audit.
- Baseline HEAD: 267f5fcd6a367ba53155e374c71808774aa64470.
- Default branch: main.
- PR #1 is open, draft and unmerged.
- CI run 49939917227 passed on commit 216bc11c3f9964d2245a6a9d3798facc9b44d82a. The later docs-only HEAD has no corresponding new CI run.
- Repository contains Android/Kotlin, TypeScript/Fastify backend, static web-menu and web-owner assets, PostgreSQL migrations, API contract, deployment files and documentation. It is not an existing React/Vite web application.
- Existing audit identifies gaps: Android is not fully synchronized with the backend; several backend routes remain unimplemented; browser end-to-end validation is outstanding; live Neon runtime validation is outstanding; email delivery and Google Sign-In UI remain incomplete.
- Neon schema-lineage mismatch has been documented for a previously inspected project. A separate validation branch is referenced in later authentication notes. The authoritative project/branch must be resolved before database writes or migrations.
- No production deployment or production database mutation is authorized by this plan.

## 10. First active tasks
| ID | Task | Priority | Initial status |
|---|---|---|---|
| PL5-000 | Confirm authoritative Neon project/branch and schema lineage | Critical | INVESTIGATING |
| PL5-001 | Reconcile repository migration history with target validation schema | Critical | BLOCKED by PL5-000 |
| PL5-002 | Verify Android/backend integration boundaries | High | PLANNED |
| PL5-003 | Complete Neon-to-AMAL identity mapping design and tests | High | PLANNED |
| PL5-004 | Build end-to-end Digital Menu + QR acceptance checklist | High | PLANNED |
| PL5-005 | Execute browser/device pilot validation | High | BLOCKED by environment/hosting setup |

## 11. Immediate next action
Resolve the authoritative non-production Neon target and compare its live schema to repository migrations. Until that is settled, do not run migrations, modify database structure or connect the backend to an uncertain branch. In parallel, continue code-only review of Android/backend API integration and the MVP acceptance path.
