package com.paylink.paylink.settings;

import com.paylink.paylink.audit.AuditAction;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditService;
import com.paylink.paylink.wallet.LedgerEntry;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigServiceTest {

    private final InMemorySettingStore store = new InMemorySettingStore();
    private final RecordingAuditService audit = new RecordingAuditService();
    private final ConfigService config = new ConfigService(store, audit);

    @Test
    void returnsStoredDecimalValue() {
        store.save("fee.fixed.amount", "2.50");

        assertEquals(new BigDecimal("2.50"), config.getDecimal("fee.fixed.amount"));
    }

    @Test
    void updateChangesTheValueForNextRead() {
        store.save("fee.fixed.amount", "2.50");

        config.updateDecimal("admin-1", "fee.fixed.amount", new BigDecimal("3.00"));

        assertEquals(new BigDecimal("3.00"), config.getDecimal("fee.fixed.amount"));
    }

    @Test
    void negativeValueIsRejectedAndOldValueRemains() {
        store.save("fee.fixed.amount", "2.50");

        try {
            config.updateDecimal("admin-1", "fee.fixed.amount", new BigDecimal("-1.00"));
        } catch (IllegalArgumentException expected) {
            // expected
        }

        assertEquals(new BigDecimal("2.50"), config.getDecimal("fee.fixed.amount"));
        assertTrue(audit.entityIds.isEmpty());
    }

    @Test
    void successfulUpdateIsAuditedWithOldAndNewValue() {
        store.save("fee.fixed.amount", "2.50");

        config.updateDecimal("admin-1", "fee.fixed.amount", new BigDecimal("3.00"));

        assertEquals(1, audit.entityIds.size());
        assertEquals("fee.fixed.amount", audit.entityIds.get(0));
        assertEquals(Map.of("old", "2.50", "new", "3.00"), audit.lastDetails);
        assertEquals(AuditAction.SETTING_UPDATED, audit.lastAction);
    }

    static class RecordingAuditService implements AuditService {
        final List<String> entityIds = new ArrayList<>();
        Map<String, Object> lastDetails;
        AuditAction lastAction;

        @Override
        public void record(AuditActorType t, String id, AuditAction a,
                           LedgerEntry e, String reason, Map<String, Object> d) { }

        @Override
        public void record(AuditActorType t, String id, AuditAction a,
                           String entityType, String entityId, String reason,
                           Map<String, Object> d) {
            entityIds.add(entityId);
            lastAction = a;
            lastDetails = d;
        }

        @Override
        public void recordRejected(AuditActorType t, String id, AuditAction a,
                                   String entityType, String entityId, String reason,
                                   Map<String, Object> d) { }
    }
}