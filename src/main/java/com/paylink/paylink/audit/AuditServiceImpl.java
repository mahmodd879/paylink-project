package com.paylink.paylink.audit;

import com.paylink.paylink.wallet.LedgerEntry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditServiceImpl(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(
            AuditActorType actorType,
            String actorId,
            AuditAction action,
            LedgerEntry entry,
            String reason,
            Map<String, Object> details
    ) {
        AuditLog auditLog = new AuditLog(
                UUID.randomUUID(),
                actorType,
                actorId,
                action.name(),
                "LEDGER_ENTRY",
                entry.getEntryId().toString(),
                entry,
                reason,
                details
        );

        // Fails the surrounding financial transaction if this throws.
        auditLogRepository.saveAndFlush(auditLog);
    }
}