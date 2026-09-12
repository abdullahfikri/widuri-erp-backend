-- min_stock_level had DEFAULT 5 but no NOT NULL, so a null value slipped in via an
-- external/historical insert silently dropped that product from the low-stock alert
-- (in SQL, "stock <= NULL" is NULL, never TRUE). Backfill nulls to the column's
-- documented default, then lock the column down so the alert can't miss rows again.
UPDATE m_product SET min_stock_level = 5 WHERE min_stock_level IS NULL;

ALTER TABLE m_product ALTER COLUMN min_stock_level SET NOT NULL;
