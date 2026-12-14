-- =========================================
-- V9: Create Bill Inquiry Table (FR-8)
-- =========================================

CREATE TABLE bill_inquiry (
    id UUID PRIMARY KEY,

    customer_id UUID NOT NULL,
    service_id UUID NOT NULL,

    input_values JSONB NOT NULL,

    bill_amount NUMERIC(19, 2) NOT NULL,
    service_fee NUMERIC(19, 2) NOT NULL,
    total_amount NUMERIC(19, 2) NOT NULL,

    status VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',

    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_bill_inquiry_amounts
        CHECK (
            bill_amount > 0
                AND service_fee >= 0
                AND total_amount = bill_amount + service_fee
            ),

    CONSTRAINT chk_bill_inquiry_status
        CHECK (status IN ('ACTIVE', 'USED', 'EXPIRED'))
);

CREATE INDEX idx_bill_inquiry_customer_id
    ON bill_inquiry(customer_id);

CREATE INDEX idx_bill_inquiry_expires_at
    ON bill_inquiry(expires_at);
