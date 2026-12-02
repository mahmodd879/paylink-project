package com.paylink.paylink.audit;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuditLogTest {

    private AuditLog createAuditLog() {
        return new AuditLog(
                UUID.randomUUID(),
                AuditActorType.CUSTOMER,
                "customer-001",
                "TOP_UP_CONFIRMED",
                "TOP_UP",
                "topup-001",
                null,
                "Customer top-up confirmed",
                Map.of("amount", "500.00", "method", "SIMULATED_CARD")
        );
    }

    @Test
    void createAuditLog_shouldStoreAllFields() {

        AuditLog log = createAuditLog();

        assertEquals(AuditActorType.CUSTOMER, log.getActorType());
        assertEquals("customer-001", log.getActorId());
        assertEquals("TOP_UP_CONFIRMED", log.getAction());
        assertEquals("TOP_UP", log.getEntityType());
        assertEquals("topup-001", log.getEntityId());
        assertEquals("Customer top-up confirmed", log.getReason());
        assertNotNull(log.getCreatedAt());
    }

    @Test
    void createAuditLog_shouldAllowNullLedgerEntry() {

        AuditLog log = createAuditLog();

        assertNull(log.getLedgerEntry());
    }

    @Test
    void createAuditLog_shouldAllowNullDetails() {

        AuditLog log = new AuditLog(
                UUID.randomUUID(),
                AuditActorType.SYSTEM,
                "SYSTEM",
                "ACCOUNT_BLOCKED",
                "ACCOUNT_HOLDER",
                "holder-001",
                null,
                "Suspicious activity",
                null
        );

        assertNull(log.getDetails());
    }

    @Test
    void createAuditLog_shouldCopyDetailsDefensively() {

        Map<String, Object> details = new java.util.HashMap<>();
        details.put("amount", "500.00");

        AuditLog log = new AuditLog(
                UUID.randomUUID(),
                AuditActorType.CUSTOMER,
                "customer-001",
                "TOP_UP_CONFIRMED",
                "TOP_UP",
                "topup-001",
                null,
                "Top-up confirmed",
                details
        );

        details.put("amount", "1000.00");

        assertEquals("500.00", log.getDetails().get("amount"));
    }

    @Test
    void createAuditLog_shouldPreventModificationOfDetails() {

        AuditLog log = createAuditLog();

        assertThrows(
                UnsupportedOperationException.class,
                () -> log.getDetails().put("amount", "1000.00")
        );
    }

    @Test
    void createAuditLog_shouldRejectBlankActorId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AuditLog(
                        UUID.randomUUID(),
                        AuditActorType.CUSTOMER,
                        " ",
                        "TOP_UP_CONFIRMED",
                        "TOP_UP",
                        "topup-001",
                        null,
                        "Top-up confirmed",
                        null
                )
        );
    }

    @Test
    void createAuditLog_shouldRejectActionExceeding60Characters() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AuditLog(
                        UUID.randomUUID(),
                        AuditActorType.SYSTEM,
                        "SYSTEM",
                        "A".repeat(61),
                        "TOP_UP",
                        "topup-001",
                        null,
                        "Top-up confirmed",
                        null
                )
        );
    }

    @Test
    void createAuditLog_shouldRejectEntityTypeExceeding40Characters() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AuditLog(
                        UUID.randomUUID(),
                        AuditActorType.SYSTEM,
                        "SYSTEM",
                        "ACTION",
                        "A".repeat(41),
                        "entity-001",
                        null,
                        "Reason",
                        null
                )
        );
    }

    @Test
    void createAuditLog_shouldRejectEntityIdExceeding50Characters() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AuditLog(
                        UUID.randomUUID(),
                        AuditActorType.SYSTEM,
                        "SYSTEM",
                        "ACTION",
                        "WALLET",
                        "A".repeat(51),
                        null,
                        "Reason",
                        null
                )
        );
    }

    @Test
    void createAuditLog_shouldRejectBlankReason() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AuditLog(
                        UUID.randomUUID(),
                        AuditActorType.SYSTEM,
                        "SYSTEM",
                        "ACTION",
                        "WALLET",
                        "wallet-001",
                        null,
                        " ",
                        null
                )
        );
    }

    @Test
    void createAuditLog_shouldRejectReasonExceeding255Characters() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new AuditLog(
                        UUID.randomUUID(),
                        AuditActorType.SYSTEM,
                        "SYSTEM",
                        "ACTION",
                        "WALLET",
                        "wallet-001",
                        null,
                        "A".repeat(256),
                        null
                )
        );
    }

    @Test
    void createAuditLog_shouldRejectNullActorType() {

        assertThrows(
                NullPointerException.class,
                () -> new AuditLog(
                        UUID.randomUUID(),
                        null,
                        "SYSTEM",
                        "ACTION",
                        "WALLET",
                        "wallet-001",
                        null,
                        "Reason",
                        null
                )
        );
    }
}