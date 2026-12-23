-- Store the overall amount independently from category allocations.
ALTER TABLE budgets
    ADD COLUMN total_amount NUMERIC(14, 2);

-- Preserve existing budgets by using their current allocated total.
UPDATE budgets b
SET total_amount = COALESCE((
    SELECT SUM(bc.limit_amount)
    FROM budget_categories bc
    WHERE bc.budget_id = b.id
), 0);

ALTER TABLE budgets
    ALTER COLUMN total_amount SET NOT NULL;
