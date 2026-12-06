package com.paylink.paylink.audit;

import com.paylink.paylink.wallet.LedgerEntry;

import java.util.Map;

public interface AuditService {

    /** Audit of a money movement (linked to its ledger entry). */
    void record(
            AuditActorType actorType,
            String actorId,
            AuditAction action,
            LedgerEntry entry,
            String reason,
            Map<String, Object> details
    );

    /**
     * Audit of an action that has no ledger entry (admin and account
     * actions). Must run inside the caller's transaction.
     */
    void record(
            AuditActorType actorType,
            String actorId,
            AuditAction action,
            String entityType,
            String entityId,
            String reason,
            Map<String, Object> details
    );

    /**
     * Audit of a rejected attempt. It runs in its own transaction so
     * the record survives even though the caller rolls back.
     */
    void recordRejected(
            AuditActorType actorType,
            String actorId,
            AuditAction action,
            String entityType,
            String entityId,
            String reason,
            Map<String, Object> details
    );
}
