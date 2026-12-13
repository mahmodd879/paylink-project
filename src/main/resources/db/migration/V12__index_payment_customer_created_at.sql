-- FR-20: the customer payment list filters by customer and sorts by date,
-- so one composite index serves the whole query.
CREATE INDEX idx_payment_customer_created_at
    ON payment (customer_id, created_at DESC);
