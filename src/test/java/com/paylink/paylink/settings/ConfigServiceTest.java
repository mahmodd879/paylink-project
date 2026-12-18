package com.paylink.paylink.settings;

import com.paylink.paylink.audit.AuditAction;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditService;
import com.paylink.paylink.fees.FeesConfiguration;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.wallet.LedgerEntry;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
    void returnsStoredStringValue() {
        store.save("fee.promotion.biller", "ELECTROCO");
        assertEquals("ELECTROCO", config.getString("fee.promotion.biller"));
    }

    @Test
    void findStringReturnsEmptyWhenMissing() {
        assertTrue(config.findString("fee.promotion.biller").isEmpty());
    }

    @Test
    void missingDecimalSettingFailsClearly() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> config.getDecimal("missing.key"));
        assertEquals("Setting not found: missing.key", ex.getMessage());
    }

    @Test
    void invalidDecimalSettingFailsClearly() {
        store.save("fee.fixed.amount", "abc");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> config.getDecimal("fee.fixed.amount"));
        assertTrue(ex.getMessage().contains("fee.fixed.amount"));
    }

    @Test
    void blankKeyIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> config.getString(" "));
        assertThrows(IllegalArgumentException.class, () -> config.findString(""));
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

    @Test
void getDecimalWithDefaultReturnsDefaultWhenSettingIsMissing() {
    assertEquals(new BigDecimal("5"), config.getDecimal("fraud.single.min", new BigDecimal("5")));
}

@Test
void getDecimalWithDefaultPrefersTheStoredValue() {
    store.save("fraud.single.min", "10");

    assertEquals(new BigDecimal("10"), config.getDecimal("fraud.single.min", new BigDecimal("5")));
}
}