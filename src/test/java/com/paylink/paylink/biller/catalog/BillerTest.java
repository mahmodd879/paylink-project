package com.paylink.paylink.biller.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BillerTest {
    @Test
    void newBillerStartsActive() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 16, 9, 0);

        Biller biller = new Biller(
                UUID.randomUUID(),
                "ELECTRO",
                "ElectroCo",
                Biller.Protocol.REST_JSON,
                now
        );

        assertEquals(Biller.Status.ACTIVE, biller.getStatus());
        assertEquals(now, biller.getCreatedAt());
        assertEquals(now, biller.getUpdatedAt());
    }

    @Test
    void disableChangesStatusAndUpdateTime() {
        LocalDateTime createdAt = LocalDateTime.of(2026, 12, 16, 9, 0);
        LocalDateTime disabledAt = createdAt.plusMinutes(5);

        Biller biller = new Biller(
                UUID.randomUUID(),
                "ELECTRO",
                "ElectroCo",
                Biller.Protocol.REST_JSON,
                createdAt
        );

        biller.disable(disabledAt);

        assertEquals(Biller.Status.DISABLED, biller.getStatus());
        assertEquals(disabledAt, biller.getUpdatedAt());
    }
}