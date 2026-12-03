package com.paylink.paylink.audit;

import com.paylink.paylink.wallet.LedgerEntry;
import java.util.Map;

public interface AuditService {
    void record(
            AuditActorType actorType,
            String actorId,
            AuditAction action,
            LedgerEntry entry,
            String reason,
            Map<String, Object> details
    );
}