CREATE TYPE IF NOT EXISTS account_type AS ENUM ('bank', 'csv_import', 'manual');
CREATE TYPE IF NOT EXISTS category_type AS ENUM ('income', 'expense');
CREATE TYPE IF NOT EXISTS transaction_source AS ENUM ('manual', 'import', 'api');
CREATE TYPE IF NOT EXISTS budget_period AS ENUM ('weekly', 'monthly', 'yearly');
CREATE TYPE IF NOT EXISTS budget_rule_type AS ENUM ('hard_limit', 'soft_limit', 'rollover');
CREATE TYPE IF NOT EXISTS goal_status AS ENUM ('in_progress', 'completed', 'failed');
CREATE TYPE IF NOT EXISTS alert_type AS ENUM ('overlimit', 'goal_completed', 'underspending', 'bill_due');
