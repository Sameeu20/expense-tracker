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
| `intel/` | Python service for PDF parsing, ML categorization and AI (phase 2) |
| `docker-compose.yml` | Local PostgreSQL 17, Redis, core API and web app |

## Prerequisites

- Java 21+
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
- Set `JWT_SECRET` (32+ random bytes) and `SPRING_MAIL_HOST` in every real environment.

## Tests

```bash
(cd core && ./mvnw verify)   # unit tests, module-boundary check, API integration tests (need Docker)

# No Docker? Point the integration tests at a local PostgreSQL and Redis instead:
TEST_DB_URL=jdbc:postgresql://localhost:5432/expense_test TEST_REDIS_PORT=6379 (cd core && ./mvnw verify)
pnpm typecheck && pnpm build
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
