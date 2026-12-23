# Frontend API Guide

This document is the frontend contract for the current backend.

## Connection and authentication

- Use relative URLs beginning with `/api` during frontend development.
- Vite proxies `/api` to `http://localhost:8080`.
- Authentication uses the `JSESSIONID` cookie. Every authenticated request must use `credentials: 'include'`.
- JSON requests use `Content-Type: application/json`.
- Dates use `YYYY-MM-DD`; timestamps returned by the API are ISO-8601 strings.
- Money values are JSON numbers backed by decimal values. Do not rely on floating-point arithmetic for financial calculations.

```ts
async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(path, {
    ...init,
    credentials: 'include',
    headers: {
      'Content-Type': 'application/json',
      ...init.headers,
    },
  })

  if (!response.ok) {
    const error = await response.json().catch(() => ({ message: 'Request failed.' }))
    throw new Error(error.message)
  }

  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}
```

Error responses use this shape:

```ts
interface ApiError {
  timestamp: string
  status: number
  message: string
}
```

Common statuses are `400` invalid input, `401` missing session, `403` forbidden operation, `404` unavailable resource, and `409` state or uniqueness conflict.

## Endpoint summary

| Method | Path | Auth | Success |
| --- | --- | --- | --- |
| GET | `/api/status` | No | `200` |
| POST | `/api/auth/register` | No | `201` |
| POST | `/api/auth/login` | No | `200` |
| POST | `/api/auth/logout` | Yes | `204` |
| GET | `/api/auth/me` | Yes | `200` |
| PATCH | `/api/auth/me` | Yes | `200` |
| PATCH | `/api/auth/password` | Yes | `204` |
| DELETE | `/api/auth/me` | Yes | `204` |
| GET | `/api/accounts` | Yes | `200` |
| GET | `/api/accounts/{accountId}` | Yes | `200` |
| POST | `/api/accounts` | Yes | `201` |
| PATCH | `/api/accounts/{accountId}` | Yes | `200` |
| DELETE | `/api/accounts/{accountId}` | Yes | `204` |
| GET | `/api/bank-connections` | Yes | `200` |
| POST | `/api/bank-connections/link` | Yes | `200` |
| POST | `/api/bank-connections/{connectionId}/sync` | Yes | `200` |
| DELETE | `/api/bank-connections/{connectionId}` | Yes | `204` |
| GET | `/api/categories` | Yes | `200` |
| GET | `/api/categories/{categoryId}` | Yes | `200` |
| POST | `/api/categories` | Yes | `201` |
| PATCH | `/api/categories/{categoryId}` | Yes | `200` |
| DELETE | `/api/categories/{categoryId}` | Yes | `204` |
| GET | `/api/transactions` | Yes | `200` |
| GET | `/api/transactions/{transactionId}` | Yes | `200` |
| GET | `/api/transactions/options` | Yes | `200` |
| POST | `/api/transactions` | Yes | `201` |
| PATCH | `/api/transactions/{transactionId}` | Yes | `200` |
| DELETE | `/api/transactions/{transactionId}` | Yes | `204` |
| POST | `/api/transactions/import` | Yes | `201` |
| GET | `/api/transactions/export` | Yes | `200` CSV |
| GET | `/api/budgets` | Yes | `200` |
| GET | `/api/budgets/{budgetId}` | Yes | `200` |
| POST | `/api/budgets` | Yes | `201` |
| PUT | `/api/budgets/{budgetId}/categories/{categoryId}` | Yes | `200` |
| GET | `/api/goals` | Yes | `200` |
| GET | `/api/goals/{goalId}` | Yes | `200` |
| POST | `/api/goals` | Yes | `201` |
| POST | `/api/goals/{goalId}/contributions` | Yes | `200` |
| GET | `/api/alerts?unreadOnly=false` | Yes | `200` |
| PATCH | `/api/alerts/{alertId}/read` | Yes | `200` |

## Shared response types

```ts
interface AuthenticatedUser {
  id: string
  name: string
  email: string
}

interface Account {
  id: string
  name: string
  type: 'bank' | 'csv_import' | 'manual'
  balance: number
  currency: string
  institutionName: string | null
}

interface Category {
  id: string
  parentCategoryId: string | null
  name: string
  type: 'income' | 'expense'
  isDefault: boolean
}

interface Transaction {
  id: string
  amount: number
  description: string
  transactionDate: string
  source: 'manual' | 'import' | 'api'
  accountId: string
  accountName: string
  categoryId: string | null
  categoryName: string | null
}
```

## Authentication

### Register

`POST /api/auth/register`

```json
{
  "name": "Ada Lovelace",
  "email": "ada@example.com",
  "password": "Valid pass 123!"
}
```

Returns `AuthenticatedUser` and starts a session. Password length is 8–128 characters and must contain at least three character classes.

### Login and logout

`POST /api/auth/login`

```json
{ "email": "ada@example.com", "password": "Valid pass 123!" }
```

Returns `AuthenticatedUser`. `POST /api/auth/logout` returns `204`.

### Current profile

- `GET /api/auth/me` returns `AuthenticatedUser`.
- `PATCH /api/auth/me` accepts at least one of `name` and `email`, then returns `AuthenticatedUser`.
- `PATCH /api/auth/password` accepts `currentPassword` and `newPassword`, then returns `204`.
- `DELETE /api/auth/me` accepts `{ "currentPassword": "..." }`, permanently deletes the user, and returns `204`.

## Accounts

- `GET /api/accounts` returns `Account[]`, ordered by name.
- `GET /api/accounts/{accountId}` returns one `Account`.
- `POST /api/accounts` accepts `{ "name": "Wallet", "currency": "AUD" }` and returns an `Account`.
- `PATCH /api/accounts/{accountId}` accepts at least one of `name` and `currency`, then returns an `Account`; bank-account currency is provider-controlled.
- `DELETE /api/accounts/{accountId}` deletes a manual/CSV account and its transactions, then returns `204`. Use the bank disconnect endpoint for a `bank` account.

Account names are unique per user ignoring case. Currency is a three-letter code and defaults to `AUD` when creating an account.

## Bank connections

The Accounts page uses Basiq's hosted consent UI. Never ask for or send bank
credentials to this backend.

```ts
interface BankConnection {
  id: string
  provider: 'basiq'
  status: 'awaiting-consent' | 'connected' | 'error'
  lastSyncedAt: string | null
  accountCount: number
}
```

- `GET /api/bank-connections` returns `BankConnection[]`.
- `POST /api/bank-connections/link` accepts `{ "mobile": "+61412345678" }` and returns `connectionId`, `provider`, a Basiq `url`, and `expiresAt`. Open the URL with `target="_blank"` and `rel="noopener noreferrer"`.
- `POST /api/bank-connections/{connectionId}/sync` imports every cached Basiq account/transaction page and returns created/updated/ignored counts plus `syncedAt`.
- `DELETE /api/bank-connections/{connectionId}` removes the Basiq user and the locally imported Basiq accounts/transactions.

The mobile number is used for Basiq 2FA but is not stored locally. The link
response uses `Cache-Control: no-store`. Repeat sync calls are idempotent.

## Categories

- `GET /api/categories` returns global defaults plus the current user's categories as `Category[]`.
- `GET /api/categories/{categoryId}` returns one visible `Category`.
- `POST /api/categories` creates a custom category.
- `PATCH /api/categories/{categoryId}` updates an owned custom category.
- `DELETE /api/categories/{categoryId}` returns `204`; linked transactions remain but become uncategorized.

Create request:

```json
{
  "name": "Dining out",
  "type": "expense",
  "parentCategoryId": null
}
```

Update request fields are optional. Omitting `parentCategoryId` preserves the parent; sending it as `null` removes the parent. Default categories cannot be edited or deleted. A category used by transactions cannot change between `income` and `expense`.

## Transactions

### Options

`GET /api/transactions/options`

```ts
interface TransactionOptions {
  accounts: Array<{
    id: string
    name: string
    type: Account['type']
    balance: number
    currency: string
  }>
  categories: Array<{
    id: string
    name: string
    type: Category['type']
    isDefault: boolean
  }>
}
```

### List, detail, and create

- `GET /api/transactions` returns `Transaction[]`, newest transaction date first.
- `GET /api/transactions/{transactionId}` returns one `Transaction`.
- `POST /api/transactions` creates a manual transaction:

```json
{
  "amount": -24.5,
  "description": "Groceries",
  "transactionDate": "2026-09-07",
  "categoryId": "category-uuid",
  "accountName": "Everyday",
  "currency": "AUD"
}
```

Positive amounts require an income category and negative amounts require an expense category. `categoryId` and `currency` are optional. If the supplied account name does not exist, the account is created automatically.

### Update and delete

`PATCH /api/transactions/{transactionId}` accepts at least one field:

```json
{
  "amount": -30,
  "description": "Weekly groceries",
  "transactionDate": "2026-09-08",
  "categoryId": null,
  "accountId": "account-uuid"
}
```

Omitting `categoryId` preserves it; sending `null` removes it. CSV-imported and API-sourced transactions allow category-only updates; provider-controlled fields are read-only. Manual transactions allow full updates and deletion. `DELETE /api/transactions/{transactionId}` returns `204`.

### CSV import and export

Import uses multipart form data and query parameters:

```ts
const form = new FormData()
form.append('file', file)

const params = new URLSearchParams({ accountName: 'Everyday', currency: 'AUD' })
const response = await fetch(`/api/transactions/import?${params}`, {
  method: 'POST',
  credentials: 'include',
  body: form,
})
```

Do not manually set `Content-Type` for `FormData`. The response is:

```ts
interface ImportResult {
  importedCount: number
  accountId: string
  accountName: string
}
```

`GET /api/transactions/export` returns a CSV blob. Do not parse it as JSON.

Import accepts the original headerless `Date,Amount,Description,Balance` format and a fifth optional category-name column, as demonstrated by `CSVData_example_with_categories.csv`. With headers, `Category` and `Balance` / `Statement Balance` are located by name. A category name first reuses a compatible global default, ignoring case; otherwise the bank-import semantic mapping tries another compatible default. Mapping never selects or creates a user-owned category. Unknown, custom/private, empty, or income/expense-incompatible categories remain uncategorized and can be assigned manually in Transaction History after import.

## Budgets

```ts
type BudgetPeriod = 'weekly' | 'monthly' | 'yearly'
type BudgetRuleType = 'hard_limit' | 'soft_limit' | 'rollover'

interface BudgetLimit {
  id: string
  categoryId: string
  categoryName: string
  limitAmount: number
  ruleType: BudgetRuleType
}

interface Budget {
  id: string
  name: string
  totalAmount: number
  period: BudgetPeriod
  startDate: string
  endDate: string
  categoryLimits: BudgetLimit[]
}
```

- `GET /api/budgets` returns `Budget[]`.
- `GET /api/budgets/{budgetId}` returns one `Budget`.
- `POST /api/budgets` creates a budget and calculates its inclusive end date:

```json
{ "name": "September", "totalAmount": 3500, "period": "monthly", "startDate": "2026-09-01" }
```

- `PUT /api/budgets/{budgetId}/categories/{categoryId}` creates or replaces a limit:

```json
{ "limitAmount": 500, "ruleType": "hard_limit" }
```

`ruleType` is optional and defaults to `hard_limit`. Only expense categories accept spending limits. If existing or newly recorded spending exceeds the limit, an `overlimit` alert is generated.

## Savings goals

```ts
interface Goal {
  id: string
  name: string
  targetAmount: number
  currentAmount: number
  progressPercent: number
  targetDate: string
  status: 'in_progress' | 'completed' | 'failed'
}
```

- `GET /api/goals` returns `Goal[]`.
- `GET /api/goals/{goalId}` returns one `Goal`.
- `POST /api/goals` creates a goal:

```json
{ "name": "Holiday", "targetAmount": 3000, "targetDate": "2027-01-31" }
```

- `POST /api/goals/{goalId}/contributions` adds progress:

```json
{ "amount": 250 }
```

Contributions must be positive. The response is the updated `Goal`. Reaching the target changes its status to `completed` and generates a `goal_completed` alert. Further contributions to an already-completed goal are still accepted (the balance keeps growing) but do not generate another `goal_completed` alert.

## Alerts

```ts
interface Alert {
  id: string
  budgetId: string | null
  categoryId: string | null
  goalId: string | null
  type: 'overlimit' | 'goal_completed' | 'underspending' | 'bill_due'
  message: string
  read: boolean
  triggeredAt: string
}
```

- `GET /api/alerts` returns all alerts newest first.
- `GET /api/alerts?unreadOnly=true` returns unread alerts only.
- `PATCH /api/alerts/{alertId}/read` marks an alert as read and returns the updated `Alert`.

## Frontend-only routes

The landing page (`/`) and About page (`/about`) are Vue routes. They do not call dedicated backend endpoints.
