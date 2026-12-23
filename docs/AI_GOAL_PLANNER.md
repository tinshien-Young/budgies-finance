# AI Goal Planner

The Savings Goals page includes **Help me reach this goal** for each goal in progress.
Users choose the goal currency and optionally describe preferences before generating a plan.
The plan is advisory: it does not change budgets, transactions, contributions, or goals.

## Enable Groq

1. Create your own key at https://console.groq.com/keys.
2. Set `LLM_API_KEY` in your local `tracker-backend/.env` file. Git ignores this file.

   ```properties
   LLM_API_KEY=
   LLM_BASE_URL=https://api.groq.com/openai/v1
   LLM_MODEL=openai/gpt-oss-20b
   ```

3. Restart the backend from `tracker-backend` with `./gradlew bootRun`.
   If port 8080 is in use, try
   `./gradlew bootRun --args='--server.port=8081'` and a Vite proxy pointing to 8081.
4. Sign in, open `/goals`, expand an active goal's planner, and generate a plan.

Do not put the key in frontend variables (`VITE_*`), commit it, or paste it into chat.
An empty key leaves normal app features available; generating a plan returns a clear 503 setup message.
No automatic external requests occur on page load.

## Free provider options (checked 2026-10-03)

- **Groq (selected default):** free plan with model-specific request and token quotas.
  The documented base free limits for `openai/gpt-oss-20b` are 30 requests/minute,
  1,000/day, 8,000 tokens/minute, and 200,000/day. Account limits can differ.
  [Limits](https://console.groq.com/docs/rate-limits),
  [keys](https://console.groq.com/keys),
  [data handling](https://console.groq.com/docs/your-data).
- **Gemini:** selected models have a free tier; free-tier content can be used to
  improve Google's products. Review the terms before sending financial information.
  [Pricing](https://ai.google.dev/gemini-api/docs/pricing),
  [keys](https://aistudio.google.com/apikey).
- **OpenRouter:** offers free model variants with quotas and provider-specific
  availability and data policies.
  [Limits](https://openrouter.ai/docs/api_reference/limits),
  [keys](https://openrouter.ai/settings/keys).

The integration uses a chat-completions endpoint with strict JSON Schema output.
The default Groq model supports this mode. Changing providers requires choosing an
endpoint and model that support the same request format; not every free model does.
The application does not guarantee a free bill if an operator enables paid billing.

## API

`POST /api/goals/{goalId}/plan`, authenticated session required:

```json
{"currency":"AUD","preferences":"Keep groceries unchanged."}
```

Response contains `facts` (server-calculated), `advice` (`summary`, `suggestions`,
`assumptions`), and `generatedAt`. Responses use `Cache-Control: no-store`.
Plans exist only in the current page state and are invalidated when goal amounts,
target dates, currency or preferences change.

Errors: 400 invalid input; 401 unauthenticated; 404 missing/other user's goal;
409 inactive goal or missing date; 429 local cooldown or provider quota;
502 invalid/provider failure; 503 missing/rejected configuration;
504 provider timeout.

## Calculations and data boundaries

- Goal ownership is checked before any provider call.
- Remaining amount is `max(target - current, 0)`.
- Weekly pace is `remaining * 7 / days until target`, rounded up to cents.
  No weekly figure is supplied when the target is today or overdue.
- Spending uses the last 90 calendar days including today, filtered to accounts
  owned by the signed-in user and matching the selected currency.
- Monthly averages are 90-day totals divided by three, not calendar-month averages.
- Category totals are capped at the largest 20, with remaining categories aggregated.
- The external request contains goal amounts/date, calculated pace, category names
  and totals, recorded income/expense totals, limitations, and optional preferences.
  It excludes account names, user IDs, emails, goal names and transaction descriptions.
- Goal currency is a user-selected assumption because existing goals have no currency
  column. No exchange conversion occurs.
- Existing budget limits, other goals, debts and future bills are not included.
  Transfers and missing records can distort recorded income/expenses; these are not
  treated as verified disposable income.

The backend finishes its read transaction before calling the provider. It keeps keys
server-side, uses 5-second connection and 30-second request timeouts, does not follow
redirects, limits output tokens, validates the response shape/length, and sanitizes
provider failures. Untrusted model text is rendered as plain Vue text, never HTML.
The model has no tools or write access. Numerical cards always use server facts.

A per-user 30-second planner cooldown bounds repeated calls on one backend instance. This
in-memory limit resets on restart; a multi-instance deployment would need a shared
limiter. Provider quotas still apply. No automatic retries consume extra requests.

## Validation

```sh
cd tracker-backend
DEBUG=false ./gradlew test --tests '*GoalPlannerTests' --tests '*GoalLlmClientTests'
cd ../tracker-frontend
npm run build
```

The tests use H2 and a local HTTP provider stub. They check ownership, session auth,
currency/date filtering, deterministic math, empty history, overdue goals, validation,
cooldowns, request format, missing keys, provider errors and malformed responses.
A real Groq response requires your own API key and is not simulated as a successful
live integration when no key is configured.

The full suite passed with `DEBUG=false ./gradlew test --rerun-tasks` (129 tests).
This shell exports `DEBUG=release`; leaving it enabled makes two existing logging
tests select debug records instead of the expected API error records.

## Ask Budgies chat

The signed-in `/assistant` page offers a read-only conversation about goals, budgets,
and recorded spending. The sidebar links to it, and goals and budgets link with their
selected IDs. A selected ID is checked against the session user before any provider
request. The browser sends only the most recent three exchanges; conversations are not
persisted by the app. The user chooses an account currency for the spending summary.

`POST /api/assistant/ask` accepts a question (at most 500 characters), currency,
optional `goalId`/`budgetId`, and up to six prior user/assistant turns (at most 1,000
characters each). It returns a short title and summary, up to 12 labeled detail cards,
review-only suggestions, assumptions, and a generation timestamp. The frontend renders
these as text, with cards for goal or budget lists. A 10-second per-user cooldown applies
on each backend instance.

Ask Budgies is limited to personal finance, including budgets, savings goals, spending,
income, debt, and banking. Its system prompt declines unrelated tasks such as weather
forecasts and answers only the finance portion of mixed questions. The provider must
return a boolean `inScope` in its structured output. When false, the backend discards
all generated content and returns a fixed finance redirect; missing or malformed scope
metadata is rejected. Topic classification is still model-based, so this is not a
guarantee against every prompt injection. Regression tests cover the output gate using
a stub provider; they do not measure live-model classification accuracy.

The backend supplies goal progress and time remaining, server-calculated savings rates,
budget limits and current-period spending, and 90-day category totals. It calculates a
**reference monthly limit** as the recorded 90-day monthly average plus 10%, rounded up
to the next 10 units. This is only a historical starting point for discussion. The model
cannot create or update budgets. All responses use `Cache-Control: no-store` and are
rendered as text, not HTML.
The facts also include the user's total goal count. If only the first 12 goal snapshots
fit in context, the model must say the answer is a partial list.

The chat client retries once after a provider 422, 498, 5xx, transport failure, or
invalid success response. It does not retry quota, authentication, or invalid-request
errors. Diagnostics record only status, a restricted provider error code, request ID,
and attempt number; they never record the question, financial facts, provider message,
or API key.

The provider sees the user's question and recent chat text, goal and budget names and
amounts, category names and aggregated totals. It does not receive account names,
transaction descriptions, email addresses or user IDs. Context is bounded to 12 goals,
4 budgets, 20 limits per budget and 20 categories. The selected goal or budget is
always included if owned by the user. In-memory chat clears on navigation/reload.

Validation: `DEBUG=false ./gradlew test --tests '*AssistantControllerTests' --tests '*AssistantLlmClientTests'`
inside `tracker-backend`, plus `npm run build` in `tracker-frontend`. A live provider
smoke test can use synthetic data with the configured key.
