# RegReport Dashboard

React 19 + TypeScript + Vite dashboard for the RegReport transaction and reporting services.

## Features

- JWT sign-in against txn-service `POST /api/auth/login`.
- Transaction table from `GET /api/transactions`, including status and account-reference filters and server-side pagination.
- Operational counters derived only from the currently returned transaction page; the total count comes from the API's `totalElements`.
- Report launch via `POST /api/reports/transactions` and summary retrieval via `GET /api/reports/{jobExecutionId}/summary`.
- Report executions launched during the current browser session are shown in the dashboard. Durable report history is not yet exposed by the backend API.
- Responsive desktop and mobile layouts.

## Run locally

Requirements: Node.js 22+ and npm.

```bash
cd dashboard
cp .env.example .env.development
npm install
npm run dev
```

Open http://localhost:5173.

Configure the browser-accessible API origins in `.env.development`:

- `VITE_TXN_API_URL=http://localhost:8080`
- `VITE_REPORT_API_URL=http://localhost:8081`

The two Spring services allow the configured dashboard origin through `DASHBOARD_ALLOWED_ORIGINS` (default `http://localhost:5173`). For a deployed dashboard, set this environment variable to its exact origin, not a wildcard.

## Authentication and security boundaries

- The JWT is held in React memory only and is cleared on sign-out or page reload; it is not persisted in localStorage.
- Transaction API requests use the bearer token and are authorized by txn-service roles.
- The report-service launch and summary endpoints currently have no authentication configured. The dashboard does not send a token to report-service. Keep report-service on a trusted internal network and do not expose it publicly until backend authentication/authorization is implemented.
- Use HTTPS for any non-local deployment. Do not commit credentials, real banking data, or production tokens.

## Data and verification boundaries

- Transaction metrics labelled "on this page" are calculated from the eight records returned for the current page. They are not global totals.
- "Reports launched this session" is browser-session state, not a persistent report-history API.
- The dashboard has no fabricated sample transaction data; when the API is unavailable, it displays the actual error/empty state.
- GitHub Actions runs TypeScript checks and a production Vite build. It does not prove a live Oracle connection, a browser-to-API deployment, or an end-to-end report run against Oracle.
