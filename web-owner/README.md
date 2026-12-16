# AMAL Business Studio

Lightweight, framework-free owner portal for the revenue-first Digital Menu + QR MVP.

## Features
- Email/password registration and sign-in.
- Registration creates the first business and an ACTIVE OWNER membership.
- Manage multilingual menu categories and products.
- Set ETB prices, dietary tags and availability.
- Publish only after at least one visible category and one available product exist.
- Generate and download the business menu QR as an SVG.

## API configuration

The page defaults to `https://api.amal.et`. For a staging or local deployment, set `window.AMAL_API_BASE` in `index.html` or in the hosting configuration before `app.js` loads.

The owner access token is kept in `sessionStorage` and is not persisted across browser sessions. The portal uses the API's bearer-token authentication and does not store database credentials.

## Hosting paths

Serve this folder at `/owner/`. The customer-facing menu is a separate application in `/web-menu/`; configure the hosting layer to rewrite `/m/:slug` to `/web-menu/index.html` while preserving the requested path. The API must be deployed separately at the configured API base URL.

## Current MVP limitations
- Product image upload and direct-payment settings are not part of this first owner portal.
- Password-reset email delivery is not configured yet.
- The public URL and QR are generated, but the public route rewrite and API DNS/domain must be configured by the hosting deployment.
