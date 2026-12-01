-- =========================================
-- V5: Create Ledger Entry Table
-- =========================================

CREATE TABLE ledger_entry (
                              id UUID PRIMARY KEY,

                              wallet_id UUID NOT NULL,
                              payment_id UUID,
                              hold_id UUID,
                              topup_id UUID,

                              entry_type VARCHAR(20) NOT NULL,
                              bucket VARCHAR(10) NOT NULL,
                              amount NUMERIC(19, 2) NOT NULL,

                              created_by VARCHAR(50) NOT NULL,
                              reason VARCHAR(255) NOT NULL,

                              adjustment_of_entry_id UUID,

                              created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                              CONSTRAINT fk_ledger_wallet
                                  FOREIGN KEY (wallet_id)
                                      REFERENCES wallet(id),

                              CONSTRAINT fk_ledger_hold
                                  FOREIGN KEY (hold_id)
                                      REFERENCES hold(id),

                              CONSTRAINT fk_ledger_topup
                                  FOREIGN KEY (topup_id)
                                      REFERENCES topup(id),

                              CONSTRAINT fk_ledger_adjustment
                                  FOREIGN KEY (adjustment_of_entry_id)
                                      REFERENCES ledger_entry(id),

                              CONSTRAINT chk_ledger_entry_type
                                  CHECK (
                                      entry_type IN (
                                                     'TOP_UP',
                                                     'HOLD',
                                                     'PAYMENT',
                                                     'HOLD_RELEASE',
                                                     'REFUND',
                                                     'COMMISSION',
                                                     'FEE_INCOME',
                                                     'ADJUSTMENT'
                                          )
                                      ),

                              CONSTRAINT chk_ledger_bucket
                                  CHECK (bucket IN ('AVAILABLE', 'HELD')),

                              CONSTRAINT chk_ledger_amount
                                  CHECK (amount <> 0),

                              CONSTRAINT chk_ledger_adjustment_reference
                                  CHECK (
                                      (entry_type = 'ADJUSTMENT'
                                          AND adjustment_of_entry_id IS NOT NULL)
                                          OR
                                      (entry_type <> 'ADJUSTMENT'
                                          AND adjustment_of_entry_id IS NULL)
                                      )
);

-- Indexes for balance calculations and transaction lookup

CREATE INDEX idx_ledger_wallet_bucket
    ON ledger_entry(wallet_id, bucket);

CREATE INDEX idx_ledger_hold
    ON ledger_entry(hold_id);

CREATE INDEX idx_ledger_topup
    ON ledger_entry(topup_id);

CREATE INDEX idx_ledger_payment
    ON ledger_entry(payment_id);