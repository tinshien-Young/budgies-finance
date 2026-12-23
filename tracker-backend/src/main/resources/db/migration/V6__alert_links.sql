-- Link alerts to the category/goal that triggered them, instead of relying on
-- free-text message matching for dedup and lookup.
ALTER TABLE alerts
    ADD COLUMN category_id UUID REFERENCES categories(id) ON DELETE SET NULL,
    ADD COLUMN goal_id     UUID REFERENCES goals(id) ON DELETE CASCADE;

CREATE INDEX idx_alerts_category_id ON alerts(category_id);
CREATE INDEX idx_alerts_goal_id ON alerts(goal_id);

-- At most one overlimit alert per budget period + category, enforced at the
-- database level so it holds even under concurrent transaction inserts.
CREATE UNIQUE INDEX uq_alerts_budget_category_type
    ON alerts(budget_id, category_id, type)
    WHERE budget_id IS NOT NULL AND category_id IS NOT NULL;
