-- =========================================
-- V4: Create Hold Table
-- =========================================

CREATE TABLE hold (
                      id UUID PRIMARY KEY,

                      wallet_id UUID NOT NULL,
                      payment_id UUID NOT NULL UNIQUE,

                      amount NUMERIC(19, 2) NOT NULL,

                      status VARCHAR(10) NOT NULL DEFAULT 'ACTIVE',

                      created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                      resolved_at TIMESTAMP,

                      CONSTRAINT fk_hold_wallet
                          FOREIGN KEY (wallet_id)
                              REFERENCES wallet(id),

                      CONSTRAINT chk_hold_amount
                          CHECK (amount > 0),

                      CONSTRAINT chk_hold_status
                          CHECK (status IN ('ACTIVE', 'CAPTURED', 'RELEASED')),

                      CONSTRAINT chk_hold_resolution
                          CHECK (
                              (status = 'ACTIVE' AND resolved_at IS NULL)
                                  OR
                              (status IN ('CAPTURED', 'RELEASED')
                                  AND resolved_at IS NOT NULL)
                              )
);

CREATE INDEX idx_hold_wallet_id
    ON hold(wallet_id);