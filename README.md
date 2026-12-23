# Budgies | Personal finance and budgeting

Budgies brings transactions, budgets and savings goals into one dashboard. Import a CSV statement, set a monthly limit for groceries and track how much you can put toward a goal.

Built with **Vue 3, TypeScript, Spring Boot and PostgreSQL** by [the project team](#team). This repository contains a snapshot of our collaborative work.

**Try it locally** — [set up PostgreSQL](#database-setup), [start the backend with demo data](#local-demo) and [run the frontend](#run-the-frontend). The two sample CSVs contain the same 40 fictional transactions, with and without categories. The demo runs without external API keys. Live bank sync and AI features require separate configuration.

<a id="table-of-contents"></a>
## Table of Contents

- [Project Overview](#project-overview)
- [Current Implementation Status](#current-implementation-status)
- [Technology Stack](#technology-stack)
- [Repository Structure](#repository-structure)
- [Local Setup](#local-setup)
- [Database Setup](#database-setup)
- [Run the Backend](#run-the-backend)
- [Run the Frontend](#run-the-frontend)
- [Local Demo](#local-demo)
- [Frontend Integration Rules](#frontend-integration-rules)
- [API Reference](#api-reference)
- [CSV Import and Export](#csv-import-and-export)
- [End-to-End Smoke Test](#end-to-end-smoke-test)
- [Monitoring and Password Security](#monitoring-and-password-security)
- [Developer Error Logs](#developer-error-logs)
- [Automated Tests](#automated-tests)
- [Troubleshooting](#troubleshooting)
- [Team](#team)

<a id="project-overview"></a>
## Project Overview

The application provides:

- Secure user registration, login, logout, profile updates, and password changes.
- User-owned accounts and transactions.
- Manual income and expense entry.
- CSV bank-statement import and CSV transaction export.
- Basiq-hosted bank consent and idempotent API transaction import.
- Global default categories and user-created categories.
- Budgets, savings goals, progress tracking, and alerts.

All authenticated data is scoped to the current user. Accounts, transactions, custom categories, budgets, goals, and alerts cannot be accessed across users.

[Back to table of contents](#table-of-contents)

<a id="current-implementation-status"></a>
## Current Implementation Status

| Area | Status | Notes |
| --- | --- | --- |
| Registration and login | Implemented | Session-based authentication; passwords hashed with Spring Security's `PasswordEncoder`. |
| Profile and password updates | Implemented | Authenticated users only. |
| Manual transactions | Implemented | Positive amount = income; negative amount = expense. |
| Transaction history | Implemented | Returned newest transaction date first. |
| Account CRUD | Implemented | Session-protected and scoped to the current user. |
| CSV import / export | Implemented | Headered and headerless formats; atomic import; UTF-8 CSV with BOM. |
| Bank API import | Implemented | Basiq-hosted consent; idempotent account/transaction sync. |
| Transaction detail/edit/delete | Implemented | Manual transactions fully editable/deletable; imported transactions can only have their category reassigned or cleared. |
| Dashboard data APIs | Implemented | Charts are composed client-side from the accounts/transactions/categories/budgets APIs; no dedicated endpoint. |
| Budgets, goals, and alerts | Implemented | Includes category limits, goal contributions, completion alerts, and read status. |
| AI Goal Planner / Ask Budgies | Implemented | See [docs/AI_GOAL_PLANNER.md](docs/AI_GOAL_PLANNER.md). |
| Developer error logging | Implemented | Persistent ECS JSON logs with safe request context, rotation, and redaction. |


[Back to table of contents](#table-of-contents)

<a id="technology-stack"></a>
## Technology Stack

- Frontend: Vue 3, TypeScript, Vite, Pinia, Vue Router, Chart.js.
- Backend: Java 17, Spring Boot 3.5, Spring MVC, Spring Data JPA, Spring Boot Actuator, Flyway.
- Authentication: server-side HTTP session with a `JSESSIONID` cookie.
- Password security: Spring Security Crypto with PBKDF2 for new hashes and BCrypt compatibility for existing hashes.
- Database: PostgreSQL.
- Tests: Spring Boot Test, MockMvc, JUnit 5, Mockito, AssertJ, H2 test database.

[Back to table of contents](#table-of-contents)

<a id="repository-structure"></a>
## Repository Structure

```text
.
|-- tracker-backend/            Spring Boot backend
|   |-- src/main/java/          Application source
|   |-- src/main/resources/     Application configuration
|   |   `-- db/migration/       Flyway database migrations
|   `-- src/test/               Backend tests
|-- tracker-frontend/           Vue frontend
|-- docs/                       Feature-specific setup guides (AI planner, bank import)
|-- CSVData_example.csv         Example headerless bank statement
|-- FRONTEND_API.md             Frontend-focused API contract
`-- README.md
```

[Back to table of contents](#table-of-contents)

<a id="local-setup"></a>
## Local Setup

### Prerequisites

- Java 17.
- PostgreSQL.
- Node.js `22.18+` or `24.12+`, as required by the frontend package.
- npm.

[Back to table of contents](#table-of-contents)

<a id="database-setup"></a>
## Database Setup

1. **Create the database** (name must match `POSTGRES_DB` below):

   ```powershell
   createdb finance_tracker
   # or, in psql/pgAdmin: CREATE DATABASE finance_tracker;
   ```

2. **Configure the backend.** Copy `tracker-backend/.env.example` to `tracker-backend/.env`
   and set your Postgres password (everything else already has a working default):

   ```properties
   POSTGRES_PASSWORD=your_password
   ```

   `BASIQ_API_KEY` and `LLM_API_KEY` in that file are optional — they enable bank
   sync ([docs/BANK_API_IMPORT.md](docs/BANK_API_IMPORT.md)) and the AI Goal
   Planner / Ask Budgies ([docs/AI_GOAL_PLANNER.md](docs/AI_GOAL_PLANNER.md))
   respectively, and the rest of the app works without them. Using a non-`public`
   schema? Just set `POSTGRES_SCHEMA=your_schema` — Flyway creates it for you.

3. **That's it.** Flyway applies every migration in
   `tracker-backend/src/main/resources/db/migration/` automatically the next time
   the backend starts (see [Run the Backend](#run-the-backend)); `spring.jpa.hibernate.ddl-auto=validate`
   then just checks Hibernate's entities agree with the schema Flyway created.
   If your database already had the full schema from before this project switched
   to Flyway, it's baselined automatically on first startup instead of re-running
   anything.

[Back to table of contents](#table-of-contents)

<a id="run-the-backend"></a>
## Run the Backend

From the repository root:

```powershell
cd tracker-backend
./gradlew bootRun
```

A successful startup ends with output similar to:

```text
Tomcat started on port 8080
Started FinanceTrackerApplication
```

Check the backend without authentication:

```text
GET http://localhost:8080/api/status
```

Expected response:

```json
{
  "application": "Personal Finance & Budget Tracker",
  "status": "running"
}
```


[Back to table of contents](#table-of-contents)

<a id="run-the-frontend"></a>
## Run the Frontend

The Savings Goals page includes an optional AI Goal Planner and Ask Budgies provides
read-only chat about goals and budgets. See [docs/AI_GOAL_PLANNER.md](docs/AI_GOAL_PLANNER.md)
for setup, provider options, and data handling.

In a second terminal, from the repository root:

```powershell
cd tracker-frontend
npm ci
npm run dev
```

The Vite development server proxies relative `/api` requests to `http://localhost:8080`.
Frontend code should call `/api/...`, not a hard-coded backend URL.

[Back to table of contents](#table-of-contents)

<a id="local-demo"></a>
## Local Demo

Use a local development database and start the backend with the `dev` profile to load sample transactions.

```powershell
cd tracker-backend
./gradlew bootRun --args='--spring.profiles.active=dev'
```

This creates the account below with an "Everyday Checking" account containing
salary deposits and a mix of bill, grocery, transport, entertainment, and
shopping transactions. Seeding is idempotent and skipped automatically if the
account already exists, and only ever runs under the `dev` profile, never in
production or tests.

| Field | Value |
| --- | --- |
| Email | `demo@example.com` |
| Password | `Password123!` |

Once logged in, follow the [End-to-End Smoke Test](#end-to-end-smoke-test) for a
step-by-step walkthrough of the implemented functionality.

[Back to table of contents](#table-of-contents)

<a id="frontend-integration-rules"></a>
## Frontend Integration Rules

1. Send all API paths as relative URLs such as `/api/auth/login` and `/api/transactions`.
2. Include `credentials: 'include'` in authenticated `fetch` requests so the browser sends `JSESSIONID`.
3. Send JSON requests with `Content-Type: application/json`.
4. Do not manually set `Content-Type` when sending `FormData`; the browser must add the multipart boundary.
5. Treat HTTP `401` as an expired or missing session and return the user to login.
6. Read the JSON `message` field for backend validation errors.
7. Store monetary values as numbers or decimal strings without currency symbols in JSON requests.
8. Use `YYYY-MM-DD` for transaction dates sent as JSON.

There is no separate bearer token. Authentication is represented only by the session cookie.

### Standard error response

```json
{
  "timestamp": "2026-08-25T00:30:00Z",
  "status": 400,
  "message": "Amount must not be zero."
}
```

| Status | Meaning |
| --- | --- |
| `200 OK` | Request completed successfully. |
| `201 Created` | A user, account, transaction, budget, goal, or import was created. |
| `204 No Content` | Logout, password change, or deletion completed; do not parse JSON. |
| `400 Bad Request` | Invalid request fields or business validation failure. |
| `401 Unauthorized` | Missing session, expired session, or invalid login credentials. |
| `403 Forbidden` | The authenticated user cannot modify the requested resource. |
| `404 Not Found` | The resource does not exist or is not visible to the current user. |
| `409 Conflict` | Duplicate data, read-only transaction, completed goal, or concurrent update conflict. |

[Back to table of contents](#table-of-contents)

<a id="api-reference"></a>
## API Reference

Base URL during frontend development: the current Vite origin, using relative paths
beginning with `/api`. For direct API testing: `http://localhost:8080`.

The full request/response contract — every endpoint, request/response shapes, and
fetch examples — lives in [`FRONTEND_API.md`](FRONTEND_API.md). Frontend code should
follow that document rather than duplicating examples here.

[Back to table of contents](#table-of-contents)

<a id="csv-import-and-export"></a>
## CSV Import and Export

Headered, minimum three-column format:

```csv
Date,Amount,Description
2026-08-21,-7.63,City bus fare
2026-08-20,120.00,Salary
```

Headerless bank-statement format used by `CSVData_example.csv`:

```csv
21/08/2026,"-7.63","City bus fare","+2540.00"
20/08/2026,"-48.10","Market groceries","+2547.63"
```

- Dates may use `YYYY-MM-DD` or `DD/MM/YYYY`; amounts may include `+`, `-`, `$`,
  thousands separators, or parenthesized negatives.
- Without a header, column 4 is an optional running balance and column 5 is an
  optional category name (see `CSVData_example_with_categories.csv`). With a header,
  `Balance` / `Statement Balance` and `Category` are located by name instead.
- A numeric balance on the first data row becomes the account's new statement
  balance; otherwise signed amounts are added to the account's existing balance.
- Category-name matching never selects or creates a user-owned category — see
  [`FRONTEND_API.md`](FRONTEND_API.md#transactions) for the full mapping rules.

Limits and failure behavior: 5 MB max file size, 10,000 transactions max, zero
amounts rejected, and import is atomic (one invalid row rejects the whole file, with
the row number in the error message). Re-importing the same file creates duplicates —
automatic duplicate detection is not implemented.

Exports use columns `Date,Amount,Description,Account,Category,Source`, UTF-8 with a
BOM, newest-first, and contain only the current user's transactions.

[Back to table of contents](#table-of-contents)

<a id="end-to-end-smoke-test"></a>
## End-to-End Smoke Test

This sequence verifies the complete implemented workflow from the frontend:

1. Start PostgreSQL, then start the backend — Flyway applies every migration automatically.
2. Confirm `/api/status` returns `running`.
3. Start the Vite frontend.
4. Register a new user and confirm the response email is lowercase.
5. Refresh the browser and call `/api/auth/me`; the user should remain logged in.
6. Call `/api/transactions/options`; default expense categories should be available.
7. Create a negative manual transaction using one default expense category.
8. Create a positive manual transaction without a category.
9. List transactions and verify the newest date appears first.
10. Import `CSVData_example.csv` into an account such as `CommBank Everyday`.
11. Confirm the import count and list the imported transactions.
12. Export transactions and open the downloaded CSV.
13. Log out and confirm `/api/transactions` now returns `401`.
14. Register a second user and confirm the first user's accounts and transactions are not returned.
15. Create a weekly budget, set a category limit, and create spending above the limit.
16. Confirm an `overlimit` alert is generated and can be marked as read.
17. Create a savings goal and add contributions until its status becomes `completed`.
18. Confirm a `goal_completed` alert is generated.
19. With `BASIQ_API_KEY` configured, create a consent link from Accounts, complete the Basiq Sandbox flow, and sync.
20. Sync again and confirm account/transaction counts do not duplicate; disconnect and confirm only Basiq-imported data is removed.

[Back to table of contents](#table-of-contents)

<a id="monitoring-and-password-security"></a>
## Monitoring and Password Security

Spring Boot Actuator exposes application metrics at `http://localhost:8080/actuator/metrics`.
Two custom timers are recorded — `finance.login.requests` (`POST /api/auth/login`) and
`finance.categories.requests` (all `/api/categories` requests) — each with `COUNT`,
`TOTAL_TIME`, and `MAX` measurements, filterable by `method`, `status`, and `outcome`
tags, e.g.:

```text
GET http://localhost:8080/actuator/metrics/finance.login.requests?tag=method:POST&tag=status:401&tag=outcome:client_error
```

The in-memory registry resets on restart; it can later be replaced with a persistent
monitoring backend without changing the request instrumentation.

Passwords are never stored or compared with direct string equality. A
`DelegatingPasswordEncoder` creates salted `{pbkdf2}` hashes for new passwords,
retains BCrypt verification for existing hashes, and is used for every login and
password-change check via `PasswordEncoder.matches(...)`.

[Back to table of contents](#table-of-contents)

<a id="developer-error-logs"></a>
## Developer Error Logs

Handled API errors and unexpected exceptions are written as one Elastic Common Schema
(ECS) JSON object per line, by default to:

```text
tracker-backend/logs/finance-tracker.json.log
```

The path can be changed with `APP_LOG_FILE`. The file appender rotates at 10 MB,
retains up to 30 history periods, and caps archives at 300 MB by default.

Each entry includes a `request_id`, `http_method`, `url_path`, `http_status`,
`error_type`/`error_message`, a sanitized `error.stack_trace`, and (when authenticated)
`user_id`. Request bodies, query parameters, cookies, auth headers, tokens, passwords,
and raw session IDs are never logged. The browser only ever sees the normal safe API
error plus an `X-Request-ID` header for correlation.

Follow the log file live, and find an entry by its request ID:

```powershell
Get-Content tracker-backend/logs/finance-tracker.json.log -Wait
Select-String -Path tracker-backend/logs/finance-tracker.json.log -Pattern '<request-id>'
```

[Back to table of contents](#table-of-contents)

<a id="automated-tests"></a>
## Automated Tests

### Backend

```powershell
cd tracker-backend
./gradlew test                    # run tests (in-memory H2, no Postgres needed)
./gradlew test jacocoTestReport   # also generate a coverage report
```

- Test report: `tracker-backend/build/reports/tests/test/index.html`
- Coverage report: `tracker-backend/build/reports/jacoco/test/html/index.html` (no
  minimum threshold is enforced)

Tests live under `tracker-backend/src/test/java/com/budgies/finance/`: feature-level
`*ControllerTests` exercise each API end-to-end through MockMvc against the H2
database, and package-scoped tests (e.g. `budget/service`, `banking/service`,
`api/logging`, `assistant`, `goal/planning`) are focused Mockito unit tests against
individual services. `BasiqClientTests`, `AssistantLlmClientTests`, and
`GoalLlmClientTests` stand up a local `HttpServer` to exercise the HTTP clients that
talk to Basiq and the AI provider without hitting the real services.

`blackbox/EndToEndSmokeTest` is a RestAssured suite that automates most of the manual
[End-to-End Smoke Test](#end-to-end-smoke-test) above (steps 1-18). It boots the real
app on a random port (`@SpringBootTest(webEnvironment = RANDOM_PORT)`) and drives it
purely over HTTP with no MockMvc shortcut and no access to Spring beans or
repositories, carrying the session the same way a browser would via the `JSESSIONID`
cookie. Steps 19-20 (the live Basiq sandbox consent flow) still require a real
`BASIQ_API_KEY` and a browser, so they remain manual-only.

Flyway is disabled for tests (`spring.flyway.enabled=false` in
`src/test/resources/application.properties`); H2's schema is generated straight from
the JPA entities instead, since the Postgres-specific migrations don't apply to H2.

### Frontend

Vitest specs cover validation helpers, the API client, and the UI store
(`src/lib/__tests__/`, `src/services/__tests__/`, `src/stores/__tests__/`):

```powershell
cd tracker-frontend
npm run test         # vitest run
npm run type-check   # vue-tsc only, faster
npm run build        # runs type-check, then the production build
```

### Continuous Integration

`.github/workflows/ci.yml` runs on every push and pull request to `main`:

- **Backend job** — runs `./gradlew test jacocoTestReport`, then uploads the test
  results and the JaCoCo coverage report as workflow artifacts
  (`backend-test-results`, `backend-coverage-report`).
- **Frontend job** — runs `npm ci`, `npm run test` (Vitest), then `npm run build`
  (type-check plus production build).

To view coverage from a CI run: open the run under the **Actions** tab, then
download the `backend-coverage-report` artifact from the backend job and open its
`html/index.html`.

[Back to table of contents](#table-of-contents)

<a id="troubleshooting"></a>
## Troubleshooting

### `Schema-validation: missing table [accounts]`

The backend connected to PostgreSQL, but Flyway didn't run. Check the startup logs
for a `Flyway` error (often a wrong `POSTGRES_PASSWORD`/`POSTGRES_DB`, or a
`FlywayValidateException` if the database already had tables without a
`flyway_schema_history` row — see `spring.flyway.baseline-*` in `application.properties`).

### `Port 8080 was already in use`

Another backend process is already listening on port 8080. Stop the older process before starting another instance, or temporarily override `server.port`.

### Browser requests return `401` after login

Check that every authenticated request uses `credentials: 'include'`. Use the Vite `/api` proxy instead of hard-coding a different origin.

### CSV import returns a row error

The entire file was rejected and no rows were saved. Use the row number in the error message and verify its date, amount, and description columns.

### Backend starts but the frontend cannot reach it

Confirm the backend is on port 8080, the frontend is running through Vite, and requests use relative `/api/...` paths.

[Back to table of contents](#table-of-contents)

<a id="team"></a>
## Team

- Edbert: database, integrations, project management.
- Yizhen: backend.
- David: backend.
- Edward: frontend.
- Amogh: frontend.

[Back to table of contents](#table-of-contents)
