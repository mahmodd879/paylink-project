-- =========================================
-- V14: Asynchronous biller callback log (FR-14, hard case #6)
-- =========================================

-- Every callback delivery is recorded, including the duplicates that are
-- ignored and the contradictory ones that are rejected. The payment row holds
-- the authoritative state; this table is the audit trail AC-02 asks for
-- ("ignore the duplicate callback and log it without processing it again").
CREATE TABLE callback_log (
    id UUID PRIMARY KEY,

    payment_reference VARCHAR(40) NOT NULL,
    success BOOLEAN NOT NULL,
    biller_reference VARCHAR(60),
    failure_reason VARCHAR(255),
    outcome VARCHAR(20) NOT NULL,

    received_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_callback_log_outcome
        CHECK (outcome IN ('APPLIED', 'DUPLICATE_IGNORED', 'REJECTED'))
);

CREATE INDEX idx_callback_log_payment_reference
    ON callback_log(payment_reference);

CREATE INDEX idx_callback_log_received_at
    ON callback_log(received_at);
