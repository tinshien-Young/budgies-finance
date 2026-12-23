-- =========================================================
-- Migration: 001_initial_schema
-- Personal Finance & Budget Tracker
-- Creates core tables: users, categories, accounts,
-- transactions, budgets, budget_categories, goals, alerts
-- =========================================================

BEGIN;

-- Needed for gen_random_uuid()
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ---------------------------------------------------------
-- Enums
-- ---------------------------------------------------------
CREATE TYPE category_type AS ENUM ('income', 'expense');
CREATE TYPE account_type AS ENUM ('bank', 'csv_import', 'manual');
CREATE TYPE transaction_source AS ENUM ('manual', 'import', 'api');
CREATE TYPE budget_period AS ENUM ('weekly', 'monthly', 'yearly');
CREATE TYPE budget_rule_type AS ENUM ('hard_limit', 'soft_limit', 'rollover');
CREATE TYPE goal_status AS ENUM ('in_progress', 'completed', 'failed');
CREATE TYPE alert_type AS ENUM ('overlimit', 'goal_completed', 'underspending', 'bill_due');

-- ---------------------------------------------------------
-- users
-- ---------------------------------------------------------
CREATE TABLE users (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email           VARCHAR(255) NOT NULL UNIQUE,
    password_hash   VARCHAR(255) NOT NULL,
    name            VARCHAR(255) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------
-- categories
-- user_id NULL => global default category (protected, not user-owned), user_id NOT NULL => user-defined category
-- parent_category_id NULL => top-level category to enable sub categorise (ex: bills -> rent, electricity, wifi), parent_category_id NOT NULL => sub-category
-- ---------------------------------------------------------
CREATE TABLE categories (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID REFERENCES users(id) ON DELETE CASCADE,
    parent_category_id  UUID REFERENCES categories(id) ON DELETE SET NULL,
    name                VARCHAR(100) NOT NULL,
    type                category_type NOT NULL DEFAULT 'expense',
    is_default          BOOLEAN NOT NULL DEFAULT false,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_categories_user_id ON categories(user_id);
CREATE INDEX idx_categories_parent_id ON categories(parent_category_id);

-- ---------------------------------------------------------
-- accounts  (can be manual or api fetched from bank acc)
-- ---------------------------------------------------------
CREATE TABLE accounts (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name                VARCHAR(100) NOT NULL,
    type                account_type NOT NULL DEFAULT 'manual',
    institution_name    VARCHAR(150),
    external_account_id VARCHAR(255),
    balance             NUMERIC(14, 2) NOT NULL DEFAULT 0,
    currency            CHAR(3) NOT NULL DEFAULT 'AUD',
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_accounts_user_id ON accounts(user_id);

-- ---------------------------------------------------------
-- transactions
-- ---------------------------------------------------------
CREATE TABLE transactions (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_id          UUID NOT NULL REFERENCES accounts(id) ON DELETE CASCADE,
    category_id         UUID REFERENCES categories(id) ON DELETE SET NULL,
    amount              NUMERIC(14, 2) NOT NULL,
    description         TEXT NOT NULL,
    transaction_date    DATE NOT NULL,
    source              transaction_source NOT NULL DEFAULT 'manual',
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_transactions_account_id ON transactions(account_id);
CREATE INDEX idx_transactions_category_id ON transactions(category_id);
CREATE INDEX idx_transactions_date ON transactions(transaction_date);

-- ---------------------------------------------------------
-- budgets
-- ---------------------------------------------------------
CREATE TABLE budgets (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name            VARCHAR(100) NOT NULL,
    period          budget_period NOT NULL DEFAULT 'monthly',
    start_date      DATE NOT NULL,
    end_date        DATE,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_budgets_user_id ON budgets(user_id);

-- ---------------------------------------------------------
-- budget_categories (join table: limit + rule per category per budget)
-- ---------------------------------------------------------
CREATE TABLE budget_categories (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    budget_id       UUID NOT NULL REFERENCES budgets(id) ON DELETE CASCADE,
    category_id     UUID NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    limit_amount    NUMERIC(14, 2) NOT NULL,
    rule_type       budget_rule_type NOT NULL DEFAULT 'hard_limit',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (budget_id, category_id)
);

CREATE INDEX idx_budget_categories_budget_id ON budget_categories(budget_id);
CREATE INDEX idx_budget_categories_category_id ON budget_categories(category_id);

-- ---------------------------------------------------------
-- goals
-- ---------------------------------------------------------
CREATE TABLE goals (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name            VARCHAR(100) NOT NULL,
    target_amount   NUMERIC(14, 2) NOT NULL,
    current_amount  NUMERIC(14, 2) NOT NULL DEFAULT 0,
    target_date     DATE,
    status          goal_status NOT NULL DEFAULT 'in_progress',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_goals_user_id ON goals(user_id);

-- ---------------------------------------------------------
-- alerts
-- ---------------------------------------------------------
CREATE TABLE alerts (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    budget_id       UUID REFERENCES budgets(id) ON DELETE CASCADE, -- budget id for budget-related alerts
    type            alert_type NOT NULL,
    message         TEXT NOT NULL,
    is_read         BOOLEAN NOT NULL DEFAULT false,
    triggered_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_alerts_user_id ON alerts(user_id);
CREATE INDEX idx_alerts_budget_id ON alerts(budget_id);

-- ---------------------------------------------------------
-- Seed: required default categories (global, user_id = NULL)
-- ---------------------------------------------------------
INSERT INTO categories (name, type, is_default) VALUES
    ('Food', 'expense', true),
    ('Entertainment', 'expense', true),
    ('Bills', 'expense', true);

-- Bills sub-categories
INSERT INTO categories (name, type, is_default, parent_category_id)
SELECT c.name, 'expense', true, p.id
FROM (VALUES ('Rent'), ('Electricity'), ('Wifi')) AS c(name)
CROSS JOIN (SELECT id FROM categories WHERE name = 'Bills' AND is_default = true) AS p;

COMMIT;