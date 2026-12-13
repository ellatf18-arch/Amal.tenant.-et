# AMAL Public Mobile-Web Menu (`/web-menu/`)

Separated lightweight web storefront designed for canonical QR URLs (`https://amal.et/m/<business-slug>`).

## Key Design Guarantees
- **Zero App Install / Zero Login:** Opens directly in any mobile browser from a standard camera QR scan.
- **Public DTO Only:** Reads only public storefront fields (`name`, `tagline`, `address`, `isOpen`, `phone`, `items`, optional `directPayments`). Private analytics (`qrScans`), billing tiers, and owner PII are excluded.
- **Ethiopian Network Optimization:** Zero framework runtime bloat (<15 KB uncompressed HTML+CSS+JS total), offline demo fallback, and explicit `Low-Data` toggle.
- **Connecting to Live Backend:** Set `window.AMAL_API_BASE = "https://api.amal.et"` in hosting HTML/CDN configuration to serve live PostgreSQL-backed `/api/v1/public/m/{slug}` data.
