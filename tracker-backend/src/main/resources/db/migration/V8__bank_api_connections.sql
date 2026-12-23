-- Persist the Basiq user mapping without storing bank credentials or mobile numbers.
CREATE TABLE bank_connections (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider            VARCHAR(40) NOT NULL,
    external_user_id    VARCHAR(255) NOT NULL,
    status              VARCHAR(32) NOT NULL,
    last_synced_at      TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    version             BIGINT NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uq_bank_connections_user_provider
    ON bank_connections(user_id, provider);

ALTER TABLE accounts
    ADD COLUMN external_provider VARCHAR(40);

CREATE UNIQUE INDEX uq_accounts_provider_external_id
    ON accounts(user_id, external_provider, external_account_id)
    WHERE external_provider IS NOT NULL AND external_account_id IS NOT NULL;

ALTER TABLE transactions
    ADD COLUMN external_provider VARCHAR(40),
    ADD COLUMN external_transaction_id VARCHAR(255),
    ADD COLUMN external_status VARCHAR(20);

CREATE UNIQUE INDEX uq_transactions_provider_external_id
    ON transactions(account_id, external_provider, external_transaction_id)
    WHERE external_provider IS NOT NULL AND external_transaction_id IS NOT NULL;

CREATE INDEX idx_transactions_external_provider
    ON transactions(external_provider);
