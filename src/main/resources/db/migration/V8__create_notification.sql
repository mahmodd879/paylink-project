-- =========================================
-- V8: Notifications (one row per payment event and channel)
-- payment_id / customer_id have no foreign key on purpose:
-- those tables belong to other modules.
-- =========================================

CREATE TABLE notification (
    id UUID PRIMARY KEY,

    payment_id UUID NOT NULL,
    customer_id UUID NOT NULL,

    notification_type VARCHAR(20) NOT NULL,
    channel VARCHAR(10) NOT NULL,
    message VARCHAR(500) NOT NULL,

    status VARCHAR(12) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    last_error VARCHAR(255),

    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,

    -- The same event delivered twice must not notify twice.
    CONSTRAINT uq_notification_event_channel
        UNIQUE (payment_id, notification_type, channel),

    CONSTRAINT chk_notification_type
        CHECK (notification_type IN ('PAYMENT_COMPLETED', 'PAYMENT_FAILED')),

    CONSTRAINT chk_notification_channel
        CHECK (channel IN ('SMS', 'EMAIL', 'PUSH')),

    CONSTRAINT chk_notification_status
        CHECK (status IN ('PENDING', 'DELIVERED', 'UNDELIVERED')),

    CONSTRAINT chk_notification_attempts
        CHECK (attempts >= 0)
);

CREATE INDEX idx_notification_payment ON notification(payment_id);
CREATE INDEX idx_notification_status ON notification(status);
