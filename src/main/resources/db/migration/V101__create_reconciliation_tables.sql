CREATE TABLE reconciliation_report (
    id UUID PRIMARY KEY,
    biller_code VARCHAR(100) NOT NULL,
    settlement_date DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    generated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_reconciliation_report_biller_date
        UNIQUE (biller_code, settlement_date)
);

CREATE TABLE reconciliation_item (
    id UUID PRIMARY KEY,
    report_id UUID NOT NULL,
    payment_id UUID,
    payment_reference VARCHAR(40) NOT NULL,
    biller_reference VARCHAR(60),
    paylink_status VARCHAR(15),
    biller_status VARCHAR(40),
    paylink_amount NUMERIC(19, 2),
    biller_amount NUMERIC(19, 2),
    difference_type VARCHAR(40) NOT NULL,
    review_status VARCHAR(20) NOT NULL,
    CONSTRAINT fk_reconciliation_item_report
        FOREIGN KEY (report_id) REFERENCES reconciliation_report(id),
    CONSTRAINT fk_reconciliation_item_payment
        FOREIGN KEY (payment_id) REFERENCES payment(id)
);

CREATE INDEX idx_reconciliation_item_report_id
    ON reconciliation_item(report_id);

CREATE INDEX idx_reconciliation_item_payment_id
    ON reconciliation_item(payment_id);