ALTER TABLE ledger_entry
    ADD CONSTRAINT uq_ledger_entry_topup_id
        UNIQUE (topup_id);