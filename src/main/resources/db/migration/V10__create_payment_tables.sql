-- =========================================
-- V10: Payment Processing (FR-9, FR-10, FR-11)
-- =========================================

-- The biller reference returned by the inquiry is needed when the payment
-- is later sent to the biller.
ALTER TABLE bill_inquiry
    ADD COLUMN provider_reference VARCHAR(60);

CREATE TABLE payment (
    id UUID PRIMARY KEY,

    reference VARCHAR(40) NOT NULL UNIQUE,
    idempotency_key VARCHAR(80) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,

    customer_id UUID NOT NULL,
    wallet_id UUID NOT NULL,
    agent_id UUID,
    service_id UUID NOT NULL,
    bill_inquiry_id UUID NOT NULL,

    bill_amount NUMERIC(19, 2) NOT NULL,
    service_fee NUMERIC(19, 2) NOT NULL,
    total_amount NUMERIC(19, 2) NOT NULL,

    state VARCHAR(15) NOT NULL DEFAULT 'INITIATED',
    failure_reason VARCHAR(255),
    biller_reference VARCHAR(60),
    hold_id UUID,

    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_payment_customer_idempotency
        UNIQUE (customer_id, idempotency_key),

    CONSTRAINT fk_payment_wallet
        FOREIGN KEY (wallet_id) REFERENCES wallet(id),

    CONSTRAINT fk_payment_bill_inquiry
        FOREIGN KEY (bill_inquiry_id) REFERENCES bill_inquiry(id),

    CONSTRAINT chk_payment_amounts
        CHECK (
            bill_amount > 0
                AND service_fee >= 0
                AND total_amount = bill_amount + service_fee
        ),

    CONSTRAINT chk_payment_state
        CHECK (
            state IN (
                'INITIATED',
                'FUNDS_HELD',
                'SENT_TO_BILLER',
                'UNKNOWN',
                'COMPLETED',
                'FAILED',
                'REJECTED',
                'REFUNDED'
            )
        )
);

CREATE INDEX idx_payment_customer_id
    ON payment(customer_id);

CREATE INDEX idx_payment_bill_inquiry_id
    ON payment(bill_inquiry_id);

CREATE INDEX idx_payment_state
    ON payment(state);

CREATE TABLE payment_status_history (
    id UUID PRIMARY KEY,

    payment_id UUID NOT NULL,

    from_status VARCHAR(15),
    to_status VARCHAR(15) NOT NULL,
    reason VARCHAR(255),
    changed_by VARCHAR(50) NOT NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_payment_status_history_payment
        FOREIGN KEY (payment_id) REFERENCES payment(id),

    CONSTRAINT chk_payment_history_from
        CHECK (
            from_status IS NULL
                OR from_status IN (
                    'INITIATED',
                    'FUNDS_HELD',
                    'SENT_TO_BILLER',
                    'UNKNOWN',
                    'COMPLETED',
                    'FAILED',
                    'REJECTED',
                    'REFUNDED'
                )
        ),

    CONSTRAINT chk_payment_history_to
        CHECK (
            to_status IN (
                'INITIATED',
                'FUNDS_HELD',
                'SENT_TO_BILLER',
                'UNKNOWN',
                'COMPLETED',
                'FAILED',
                'REJECTED',
                'REFUNDED'
            )
        )
);

CREATE INDEX idx_payment_status_history_payment_id
    ON payment_status_history(payment_id);
