# AMAL 2027 Backend (`/backend`)

Modular monolith Node.js 22 + TypeScript REST backend for **AMAL (أمل — Hope)**, prioritizing the commercial **Digital Menu + QR Code** MVP.

## Quick Commands

```bash
npm --prefix backend install
npm --prefix backend run typecheck
npm --prefix backend run build
npm --prefix backend test
npm --prefix backend run dev
```

Run database migrations against a configured PostgreSQL/Neon instance (never runs dev seeds when `NODE_ENV=production`):

- `DATABASE_URL`: application runtime login role; must be non-privileged and `NOBYPASSRLS`.
- `MIGRATION_DATABASE_URL`: separate privileged migration connection used only by the migration CLI. Do not provide it to the running API process.

```bash
npm --prefix backend run db:migrate
```

## Documentation Index

- [Backend Architecture, Security & Database Guide](docs/BACKEND_ARCHITECTURE.md)
- [API Contract Audit & Implementation Status](docs/API_IMPLEMENTATION_STATUS.md)
- [Environment Template](.env.example)
- [OpenAPI v1 Specification](api/openapi.v1.yaml)
