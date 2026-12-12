-- =========================================
-- V11: Retry tracking for UNKNOWN payments (FR-13)
-- =========================================

ALTER TABLE payment
    ADD COLUMN unknown_at TIMESTAMP,
    ADD COLUMN retry_count INT NOT NULL DEFAULT 0;

CREATE INDEX idx_payment_unknown_at
    ON payment(unknown_at);
