-- =========================================
-- V6: Create Audit Log Table
-- =========================================

CREATE TABLE audit_log (
                           id UUID PRIMARY KEY,

                           actor_type VARCHAR(10) NOT NULL,
                           actor_id VARCHAR(50) NOT NULL,

                           action VARCHAR(60) NOT NULL,

                           entity_type VARCHAR(40) NOT NULL,
                           entity_id VARCHAR(50) NOT NULL,

                           ledger_entry_id UUID,

                           reason VARCHAR(255) NOT NULL,

                           details JSON,

                           created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

                           CONSTRAINT fk_audit_ledger_entry
                               FOREIGN KEY (ledger_entry_id)
                                   REFERENCES ledger_entry(id),

                           CONSTRAINT chk_audit_actor_type
                               CHECK (
                                   actor_type IN (
                                                  'CUSTOMER',
                                                  'AGENT',
                                                  'STAFF',
                                                  'SYSTEM'
                                       )
                                   )
);

-- =========================================
-- Indexes
-- =========================================

CREATE INDEX idx_audit_ledger_entry
    ON audit_log(ledger_entry_id);

CREATE INDEX idx_audit_entity
    ON audit_log(entity_type, entity_id);

CREATE INDEX idx_audit_created_at
    ON audit_log(created_at);