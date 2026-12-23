# Basiq Bank API Import

The project integrates with Basiq v3 through Basiq's hosted consent flow. The
browser never sends bank login credentials to this application.

## 1. Create a Sandbox key

1. Create or open a Basiq developer account at <https://dashboard.basiq.io/>.
2. Use a Sandbox API key.
3. Add the key to `tracker-backend/.env`:

   ```properties
   BASIQ_API_KEY=
   BASIQ_BASE_URL=https://au-api.basiq.io
   BASIQ_VERSION=3.0
   ```

`BASIQ_API_KEY` stays in the backend only. Do not add it to Vite environment
variables or commit it to Git.

## 2. Apply the database migration

Nothing to do here — Flyway applies every migration under
`tracker-backend/src/main/resources/db/migration/` automatically on backend
startup, including `V8__bank_api_connections.sql`, which creates `bank_connections`
and adds provider identifiers to `accounts` and `transactions`. Partial unique
indexes make repeat syncs idempotent.

## 3. Run the flow

1. Start PostgreSQL, the Spring Boot backend, and the Vue frontend.
2. Register or log in.
3. Open **Accounts** and select **Connect Bank**.
4. Enter a mobile number in E.164 form, such as `+61412345678`.
5. Select **Create consent link**, then open the returned Basiq link.
6. Complete the Basiq Sandbox consent flow. Basiq documents the Hooli Open
   Banking sandbox institution as `AU00000`.
7. Return to Accounts and select **Sync bank data**.

The application reads Basiq's cached connection, account, and transaction data.
Sync does not collect credentials and does not directly submit credentials to a
bank.

### Hooli Sandbox test accounts

These credentials are for Basiq's fictional Hooli Sandbox institution only.
They are not real bank accounts or Basiq API credentials.

| Username | Password |
| --- | --- |
| `gavinBelson` | `hooli2016` |
| `richard` | `tabsnotspaces` |
| `jared` | `django` |
| `Whistler` | `ShowBox` |

The application reads Basiq's cached connection, account, and transaction data.
Sync does not collect credentials and does not directly submit credentials to a
bank.

## API sequence

| Method | Endpoint | Purpose |
| --- | --- | --- |
| `GET` | `/api/bank-connections` | List the current user's local provider mappings. |
| `POST` | `/api/bank-connections/link` | Create/reuse a Basiq user and return hosted consent URL. |
| `POST` | `/api/bank-connections/{id}/sync` | Import cached accounts and every transaction page. |
| `DELETE` | `/api/bank-connections/{id}` | Delete the Basiq user and local Basiq-imported data. |

All four endpoints require the application's `JSESSIONID` session. A connection
owned by another application user is returned as `404`.

## Sync behavior

- Basiq account IDs map to local `bank` accounts.
- Basiq transaction IDs map to local `api` transactions.
- Basiq outgoing amounts are negative and are stored with that sign.
- Account balances come from Basiq and are not recalculated from imported rows.
- Manual transactions/CSV imports cannot target a synced bank account name, and
  generic account deletion/currency changes cannot bypass provider ownership.
- Transaction pagination follows only same-origin Basiq URLs and stops after a
  bounded number of pages.
- Repeat syncs update matching provider IDs instead of inserting duplicates.
- A disappeared pending transaction is removed after a later complete sync.
- Basiq `enrich.category`, `subClass`, and `class` values are mapped to an
  existing compatible default category where possible. If no compatible
  default exists, the transaction remains uncategorised; sync never creates or
  automatically selects a user-owned category.
- Category-bearing CSV imports use the same default-only resolver, trying an
  exact default-category name before applying semantic mappings.
- A provider correction updates amount, description, date, and status. A saved
  user category is retained; uncategorised transactions and transactions whose
  amount changes sign are categorised again during sync.
- Users may change only the category on CSV/API transactions. Provider-owned
  amount/date/description/account fields and deletion remain protected.

## Security and privacy

- Bank credentials are entered on Basiq's hosted page, never in this app.
- The 2FA mobile number is forwarded for link creation and is not persisted.
- Basiq server tokens are cached only in backend memory and are never returned
  to the browser.
- The consent-link response uses `Cache-Control: no-store`.
- Provider errors are sanitized; logs contain operation/status/correlation ID,
  not keys, tokens, mobile numbers, credentials, or raw provider bodies.
- Provider pagination links are restricted to the configured origin and expected
  transaction path to prevent server-side request forgery.
- Disconnect first deletes the Basiq user, then atomically removes only local
  Basiq bank accounts and their transactions.
- Deleting the application user also deletes any Basiq user before local account
  deletion proceeds.

## Tests

The integration tests use a local HTTP provider stub; no real Basiq key or
network access is needed:

```powershell
cd tracker-backend
./gradlew test --tests com.budgies.finance.BankConnectionControllerTests
```

They cover session protection, mobile validation, hosted-link creation,
paginated sync, repeat-sync idempotency, ownership isolation, API-transaction
mutation rules, disabled configuration, and disconnect cleanup.

## Production note

The current implementation is a developer/Sandbox integration with user-driven
sync. Before production use, confirm the Basiq commercial/CDR arrangement,
consent wording, data-retention policy, operational monitoring, and whether to
add verified Basiq webhooks or scheduled refresh jobs. Do not replace hosted
consent with an endpoint that accepts bank usernames or passwords.

Official references:

- <https://api.basiq.io/reference/posttoken>
- <https://api.basiq.io/reference/createuser>
- <https://api.basiq.io/reference/postauthlink>
- <https://api.basiq.io/reference/getaccounts>
- <https://api.basiq.io/reference/gettransactions>
- <https://api.basiq.io/reference/testing>
