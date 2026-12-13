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

## Tests

```bash
(cd core && ./mvnw verify)   # unit tests, module-boundary check, PostgreSQL integration test (needs Docker)
pnpm typecheck && pnpm build
```

## Conventions

- Money is stored as integer minor units (paise) with a currency code, never as floating point (`Money`).
- Each top-level package under `com.expensetracker.core` is a Spring Modulith module; `ModularityTests` fails the build if one module reaches into another's internals.
- Database changes go through Flyway migrations in `core/src/main/resources/db/migration`.
- Defaults are Indian: INR and `Asia/Kolkata`.

## Roadmap

Phase 1 (web MVP): M0 foundation, M1 auth, M2 transactions and categories, M3 budgets, M4 daily streak and XP, M5 dashboard.
See the design doc for phases 2 to 4.
