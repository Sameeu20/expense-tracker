# Expense Tracker

A gamified expense tracker for web (and later mobile): set budgets, keep an under-budget streak,
earn XP and badges, and import Indian bank statement PDFs that are parsed and categorized automatically.

Design: [requirements and system architecture](https://claude.ai/artifact/81mJ43deDCm6T46ktzKYF7).

## Repository layout

| Path | What it is |
| --- | --- |
| `core/` | Core API: Spring Boot 4 modular monolith (auth, transactions, budgets, gamification) |
| `apps/web/` | Web app: Next.js 16 |
| `packages/api-client/` | Typed TypeScript client for the core API, shared by web and (later) mobile |
| `intel/` | Python service (FastAPI) that reads bank statement PDFs and finds spending patterns, with rules and statistics, no AI |
| `docker-compose.yml` | Local PostgreSQL 17, Redis, Mailpit, core API, intel service and web app |

## Prerequisites

- Java 21+
- Python 3.12+ (for the intel service, outside Docker)
- Node.js 22+ and pnpm 10 (`corepack enable`)
- Docker (for PostgreSQL, Redis and the integration tests)

## Run it locally

```bash
# Data stores only, then run the apps from your IDE or terminal
docker compose up -d postgres redis
(cd core && ./mvnw spring-boot:run)     # http://localhost:8080
pnpm install && pnpm dev                 # http://localhost:3000

# Or everything in containers
docker compose up --build
```

Useful URLs once the core API runs:

- API metadata: http://localhost:8080/api/v1/meta
- OpenAPI spec: http://localhost:8080/api-docs
- Swagger UI: http://localhost:8080/swagger-ui
- Health: http://localhost:8080/actuator/health
- Mailpit (emails sent by the app, when using Docker Compose): http://localhost:8025

Without Docker Compose, emails such as verification links are written to the core API's log.

## Authentication

- The core API issues a 15-minute JWT access token and a 30-day refresh token. Refresh tokens rotate on every
  use, are stored only as SHA-256 hashes, and reusing an old one revokes that whole session.
- The web app keeps both tokens in httpOnly cookies set by its own server; browser JavaScript never sees them.
  Server components that find only a refresh token redirect through `/auth/refresh`.
- Login, signup, refresh and password-reset endpoints are rate limited per IP in Redis (20 per minute by default).
  The web app's server forwards each visitor's IP in `X-Forwarded-For`, taken from the right-most
  `TRUSTED_PROXY_COUNT` entry it received (default 1: no proxy, or one proxy such as nginx in front of the web app).
  The API trusts that header only from private network addresses, plus any listed in `TRUSTED_PROXIES` (a regex).
- After 10 wrong passwords for one email within 15 minutes, sign-in for that email is blocked for the rest of
  the window, from every IP (`ACCOUNT_LOCKED`). A correct password clears the count; a password reset lifts the lock.
- Secrets: the API refuses to start without a real `JWT_SECRET` (32+ random bytes) and `INTEL_INTERNAL_TOKEN`;
  the placeholders in this repo (containing `change-me`) are accepted only with the `dev` Spring profile, which
  `./mvnw spring-boot:run`, the tests and Docker Compose use. The intel service likewise needs a real token unless
  `INTEL_DEV_MODE=true`. Also set `SPRING_MAIL_HOST` in every real environment.

### Sign in with Google

"Continue with Google" appears on the sign-in and sign-up pages once Google is configured. The web app's server
runs the OpenID Connect authorization code flow with PKCE (`/auth/google` → Google → `/auth/google/callback`),
then sends Google's ID token to `POST /api/v1/auth/oauth/google`. The API checks the token's signature against
Google's keys, the issuer, the audience (our client ids), expiry and the nonce, then signs the user in with our
usual access and refresh tokens.

- First sign-in creates an account with a verified email and no password; the user can set one in Settings.
- A Google account is linked to an existing account with the same email only if Google says the email is
  verified. If our copy of that email was never verified, its password is removed and all sessions signed out,
  so someone who registered another person's email first cannot keep access.
- Later sign-ins match on Google's stable account id (`sub`), not the email.

Setup (once):

1. In [Google Cloud Console](https://console.cloud.google.com/apis/credentials), create an OAuth client ID of
   type "Web application" (configure the consent screen first if asked: External, app name, your email).
2. Add the authorized redirect URI `http://localhost:3000/auth/google/callback` (and your real domain's later).
3. Put the values in a `.env` file at the repo root (it is git-ignored), then `docker compose up --build`:

```bash
GOOGLE_CLIENT_ID=1234-abc.apps.googleusercontent.com
GOOGLE_CLIENT_SECRET=GOCSPX-...
```

Outside Docker, the web app reads `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` and `WEB_BASE_URL`, and the API
reads `GOOGLE_CLIENT_IDS` (comma-separated, so a mobile client id can be added later).

## Tests

```bash
(cd core && ./mvnw verify)   # unit tests, module-boundary check, API integration tests (need Docker)

# No Docker? Point the integration tests at a local PostgreSQL and Redis instead:
TEST_DB_URL=jdbc:postgresql://localhost:5432/expense_test TEST_REDIS_PORT=6379 (cd core && ./mvnw verify)
pnpm typecheck && pnpm build
(cd intel && pip install -e ".[dev]" && pytest -q)
```

## Conventions

- Money is stored as integer minor units (paise) with a currency code, never as floating point (`Money`).
- Each top-level package under `com.expensetracker.core` is a Spring Modulith module; `ModularityTests` fails the build if one module reaches into another's internals.
- Database changes go through Flyway migrations in `core/src/main/resources/db/migration`.
- Defaults are Indian: INR and `Asia/Kolkata`.

## Roadmap

Phase 1 (web MVP): M0 foundation, M1 auth, M2 transactions and categories, M3 budgets, M4 daily streak and XP, M5 dashboard.

Phase 1 is complete with M5: dashboard (streak, month vs budget, daily chart, top categories, recent
transactions), `/reports` (by category, day by day, top merchants, last 6 months), CSV export
(`GET /api/v1/transactions/export.csv`, also from Settings and Reports) and account deletion
(`POST /api/v1/me/delete`, password required; everything is removed through `ON DELETE CASCADE`).

### How the streak works (M4)

- With an overall budget, each day gets an allowance at the start of the day: what is left of the month's budget
  divided by the days left. Raising the budget mid-day does not change today's allowance.
- A day counts when spending is at or below its allowance (no-spend days count). Days close within 15 minutes of
  local midnight (`StreakJob`); edits to the last 3 days re-evaluate them.
- Every 7-day streak earns 50 XP and a freeze (hold at most 2); a freeze is used automatically on an over day.
- XP: 10 per under-budget day, 30 for the first budget. Level n needs 100 × (n − 1)^1.5 XP.
See the design doc for phases 2 to 4.

### Statement reading (phase 2, intel service)

`intel/` reads text-based PDF statements from Indian banks with plain code; no AI model is involved yet.

- **Reading:** pdfplumber gives every word with its position. The table header gives the column positions
  (withdrawal, deposit, balance or a single amount column with Dr/Cr). Rows start with a date; wrapped narration
  lines are joined; reference and value-date columns are left out. Password-protected PDFs are supported.
- **Checking:** each row's amount and direction are confirmed against the running balance, and the statement
  must reconcile (opening + credits - debits = closing). Rows that don't add up are flagged for review.
- **Labelling:** merchant names are cleaned from UPI, card, NEFT and IMPS narrations, and categories are
  suggested from keyword rules, only from the categories the user has.
- **Patterns** (`POST /v1/patterns`): recurring payments and likely subscriptions, top merchants, category
  changes over the last 30 days, weekend share, unusually expensive days, and short insights built from those numbers.
- **In the app:** Import (`/import`) uploads a PDF to the core API (`POST /api/v1/imports`), which sends it to
  the intel service and keeps the rows for review. Rows that match an existing transaction (same day, direction
  and amount) start unticked; the user's own merchant rules win over the suggested category. Confirming
  (`POST /api/v1/imports/{id}/confirm`) adds the ticked rows as transactions with source `IMPORT`, which updates
  budgets and the streak. Reviews that are never finished are deleted after 7 days.
  Insights (`/insights`, `GET /api/v1/insights?months=3`) runs the pattern finder over the user's transactions.
- **Not yet:** scanned statements (pictures of pages) return `SCANNED_PDF`.
- PDFs are only held in memory for the request and are never written to disk. Calls need the
  `X-Internal-Token` header (`INTEL_INTERNAL_TOKEN`); only the core API should reach this service.
