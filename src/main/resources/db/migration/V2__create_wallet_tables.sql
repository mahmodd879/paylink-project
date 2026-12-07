-- =========================================
-- V2: Create Wallet Table
-- =========================================

CREATE TABLE wallet (
                        id UUID PRIMARY KEY,

                        account_holder_id UUID NOT NULL UNIQUE,

                        currency CHAR(3) NOT NULL,

                        version BIGINT NOT NULL DEFAULT 0,

                        created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                        CONSTRAINT fk_wallet_account_holder
                            FOREIGN KEY (account_holder_id)
                                REFERENCES account_holder(id)
);