-- =========================================
-- V15: allow the PAYMENT_UNKNOWN notification type (FR-13, FR-14)
-- =========================================

-- Payment Processing now publishes PaymentUnknown when the biller has not
-- confirmed the outcome and the funds stay held. Notifications sends it on the
-- same three channels as COMPLETED and FAILED, so the check constraint must
-- accept the new enum value.
ALTER TABLE notification
    DROP CONSTRAINT chk_notification_type;

ALTER TABLE notification
    ADD CONSTRAINT chk_notification_type
        CHECK (
            notification_type IN (
                'PAYMENT_COMPLETED',
                'PAYMENT_FAILED',
                'PAYMENT_UNKNOWN'
            )
        );
