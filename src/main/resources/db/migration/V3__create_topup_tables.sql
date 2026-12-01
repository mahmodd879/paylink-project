-- =========================================
-- V3: Create Top-up Table
-- =========================================

CREATE TABLE topup (
                       id UUID PRIMARY KEY,

                       wallet_id UUID NOT NULL,
                       customer_id UUID NOT NULL,
                       agent_id UUID,

                       amount NUMERIC(19, 2) NOT NULL,

                       method VARCHAR(15) NOT NULL,
                       status VARCHAR(10) NOT NULL DEFAULT 'PENDING',

                       created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                       confirmed_at TIMESTAMP,

                       CONSTRAINT fk_topup_wallet
                           FOREIGN KEY (wallet_id)
                               REFERENCES wallet(id),

                       CONSTRAINT fk_topup_customer
                           FOREIGN KEY (customer_id)
                               REFERENCES customer(account_holder_id),

                       CONSTRAINT fk_topup_agent
                           FOREIGN KEY (agent_id)
                               REFERENCES agent(account_holder_id),

                       CONSTRAINT chk_topup_amount
                           CHECK (amount > 0),

                       CONSTRAINT chk_topup_method
                           CHECK (method IN ('SIMULATED_CARD', 'AGENT_CASH')),

                       CONSTRAINT chk_topup_status
                           CHECK (status IN ('PENDING', 'SUCCESSFUL', 'FAILED')),

                       CONSTRAINT chk_topup_agent
                           CHECK (
                               (method = 'AGENT_CASH' AND agent_id IS NOT NULL)
                                   OR
                               (method = 'SIMULATED_CARD' AND agent_id IS NULL)
                               ),

                       CONSTRAINT chk_successful_topup_confirmation
                           CHECK (
                               status <> 'SUCCESSFUL'
                                   OR confirmed_at IS NOT NULL
                               )
);