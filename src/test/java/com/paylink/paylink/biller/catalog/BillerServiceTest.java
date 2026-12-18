package com.paylink.paylink.biller.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BillerServiceTest {
    @Test
    void newServiceStartsActiveWithItsAmountRange() {
        BillerService service = createService();

        assertTrue(service.isActive());
        assertEquals(
                0,
                new BigDecimal("10.00").compareTo(
                        service.getMinimumAmount()
                )
        );
        assertEquals(
                0,
                new BigDecimal("500.00").compareTo(
                        service.getMaximumAmount()
                )
        );
    }

    @Test
    void disableMakesServiceInactive() {
        BillerService service = createService();

        service.disable();

        assertFalse(service.isActive());
    }

    private BillerService createService() {
        Biller biller = new Biller(
                UUID.randomUUID(),
                "ELECTRO",
                "ElectroCo",
                Biller.Protocol.REST_JSON,
                LocalDateTime.of(2026, 12, 16, 9, 0)
        );

        return new BillerService(
                UUID.randomUUID(),
                biller,
                "ELECTRICITY",
                "Electricity",
                new BillerAmountRange(
                        new BigDecimal("10.00"),
                        new BigDecimal("500.00")
                )
        );
    }
    @Test
void updateChangesNameAndAmountRange() {
    BillerService service = createService();

    service.update(
            "Water",
            new BillerAmountRange(
                    new BigDecimal("15.00"),
                    new BigDecimal("750.00")
            )
    );

    assertEquals("Water", service.getName());
    assertEquals(
            0,
            new BigDecimal("15.00").compareTo(service.getMinimumAmount())
    );
    assertEquals(
            0,
            new BigDecimal("750.00").compareTo(service.getMaximumAmount())
    );
}
}