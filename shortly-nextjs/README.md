# Shortly — Next.js + TypeScript frontend for Spring Boot URL Shortener

A Next.js App Router + Tailwind CSS frontend integrated with the existing Spring Boot URL Shortener API.

## What it does

- Create short URLs with optional expiry
- Copy / open links
- View live click analytics for recent links
- Display backend Actuator health status
- Save last 15 created links in local browser storage for convenience
- Next.js Route Handlers proxy calls to Spring Boot (no browser-side CORS setup required)

## Requirements

- Node.js >= 20.9 (Node 22 is fine)
- Spring Boot backend listening on port 8080
- PostgreSQL, Redis, Kafka running as configured for the backend

## Install and run

```bash
cd shortly-nextjs
cp .env.example .env.local
npm install
npm run dev
```

Open **http://localhost:3000**.

The backend should be started separately, e.g. `./mvnw spring-boot:run` from the Spring Boot project.

## Backend routes used

- `POST http://localhost:8080/shortUrl` with JSON `{ "originalUrl": "https://...", "expiresAt": null }` -> `{ "shortCode": "...", "shortUrl": "http://localhost:8080/...", "expiresAt": null }`
- `GET http://localhost:8080/api/analytics/{shortCode}` -> `{ "shortCode": "...", "totalClicks": 12 }`
- `GET http://localhost:8080/actuator/health` -> `{ "status": "UP" }`
- `GET http://localhost:8080/{shortCode}` -> 302 redirect. The frontend opens links supplied by the backend; it does not intercept the redirect.

## Project structure

```text
app/
  api/
    shorten/route.ts                # POST proxy
    analytics/[shortCode]/route.ts # GET analytics proxy
    health/route.ts                 # GET health proxy
  globals.css
  layout.tsx
  page.tsx                        # UI (client component)
.env.example
```

## Notes

- `.env.local` contains only `BACKEND_URL` (server-side). No Next.js public browser environment variable needed.
- The Spring Boot `RateLimitFilter` uses `request.getRemoteAddr()`; because Next.js proxies requests, all users may appear to have the Next.js server IP. Before production, identify clients securely (authenticated identity or trusted gateway headers) and enforce quotas at a trusted layer. Never trust arbitrary `X-Forwarded-For` headers.
- The recent-links list is **only in localStorage**, not a backend 'list my URLs' API. It will not sync across browsers/devices.
- The analytics endpoint as implemented in the backend is publicly readable; add authentication/ownership checks before production.
- The 'API connected' indicator depends on `GET /actuator/health`; if Actuator is disabled or blocked, it may display offline while other API endpoints still work.
- Your backend's `shortUrl` is `http://localhost:8080/{code}` in development. On deployment, set `app.base-url` to the actual public redirect domain.

## Smoke test

```bash
# Backend API
curl -i http://localhost:8080/actuator/health

# Next.js proxy and backend together
curl -i -X POST http://localhost:3000/api/shorten \
  -H 'Content-Type: application/json' \
  -d '{"originalUrl":"https://example.com","expiresAt":null}'
```

## Verify code

```bash
npm run typecheck
npm run lint
npm run build
```
