# AMAL production deployment package

This directory provides a provider-neutral Docker deployment for the revenue-first Digital Menu + QR MVP.

- Dockerfile.backend builds the production Node.js 22 API image, installs production dependencies only, and includes the compiled migration runner plus SQL migrations.
- Dockerfile.web builds a Caddy image serving the public menu and owner portal.
- Caddyfile configures HTTPS routes for amal.et, www.amal.et, and api.amal.et.
- compose.yaml defines the API, web edge, and a separately invoked one-shot migration service.
- .env.production.example contains variable names and safe placeholders only.

No cloud resources, DNS, database, or production deployment are created by these files.

## Required infrastructure

1. A Docker-capable Linux host with inbound TCP 80/443 and UDP 443 available.
2. DNS A/AAAA records for amal.et, www.amal.et, and api.amal.et pointing to that host. Do not publish AAAA records unless IPv6 reaches the host.
3. A Neon/PostgreSQL production database with the approved AMAL schema and RLS policies.
4. A dedicated application login role inheriting amal_app_runtime; do not use the database owner or migration role for API traffic.
5. A separate migration-only database login with the privileges required to apply the reviewed migrations.
6. A verified operations email address for automatic TLS certificate registration.

## Configure secrets

On the host, copy deploy/.env.production.example to deploy/.env.production and replace all placeholders. Protect the file with chmod 600 and do not commit it.

DATABASE_URL is injected only into the API service. MIGRATION_DATABASE_URL is injected only into the one-shot migration service; it is not passed to the API container. The migrator receives a clearly labeled, non-secret placeholder for the shared JWT configuration validator; it does not serve HTTP traffic or issue tokens. JWT_ACCESS_SECRET must be a newly generated random value of at least 32 characters. Keep both database URLs out of source control, logs, screenshots, and chat.

The runtime login must be non-privileged and inherit amal_app_runtime. Never use neondb_owner as DATABASE_URL.

## First deployment sequence

Run commands from the repository root on the target host:

1. Review the production database target and take a provider-side backup/snapshot.
2. Validate the Compose model without starting services:

       docker compose --env-file deploy/.env.production -f deploy/compose.yaml config --quiet

3. Build the images:

       docker compose --env-file deploy/.env.production -f deploy/compose.yaml build

4. Run the migration service as a separate, reviewed operation. It uses only MIGRATION_DATABASE_URL:

       docker compose --env-file deploy/.env.production -f deploy/compose.yaml --profile ops run --rm migrate

5. Start the API and web edge:

       docker compose --env-file deploy/.env.production -f deploy/compose.yaml up -d api web

6. Verify readiness and routes:

       docker compose --env-file deploy/.env.production -f deploy/compose.yaml ps
       curl --fail https://api.amal.et/health/ready
       curl --fail -I https://amal.et/owner/
       curl --fail -I https://amal.et/m/<published-business-slug>

7. Complete authenticated owner registration, category/product CRUD, publish, QR download, and scan-to-menu browser tests before inviting pilot businesses.

Do not run migrations against an existing database until the schema lineage has been reviewed and the target is explicitly approved. The current legacy Neon project has an incompatible schema lineage; it is not a deployment target. Do not point this stack at it.

## Runtime and routing behavior

- amal.et/ redirects to /owner/.
- amal.et/owner/ serves the business owner portal.
- amal.et/m/<slug> serves the public mobile menu without a customer login.
- Static assets remain under /web-owner/ and /web-menu/.
- api.amal.et reverse-proxies to the Fastify API on the private Compose network.
- Caddy obtains and renews TLS certificates; persistent volumes retain its certificate state.
- The API listens on 0.0.0.0:3000 inside its container and has a database-backed readiness check.

## Explicit release gates not solved by container packaging

- Live Node-to-Neon runtime integration tests must pass with the dedicated non-privileged login.
- The approved production schema must be rehearsed from a genuinely fresh validation database, with migration ledger checksums recorded.
- Password-reset delivery remains disabled (HTTP 503) until a verified email provider is configured.
- Browser end-to-end tests must pass against the real deployed domains.
- DNS, host firewall, TLS issuance, backup/restore, monitoring/alerting, and operational ownership must be verified.
- Product image upload and business direct-payment profile editing remain outside this MVP slice.

A successful image build is not a successful deployment. Keep the release marked NO-GO until every applicable gate above has evidence.
