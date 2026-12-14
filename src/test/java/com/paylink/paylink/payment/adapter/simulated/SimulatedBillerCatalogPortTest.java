package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillerKey;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The demo catalog validates inputs before any biller call (FR-8). */
class SimulatedBillerCatalogPortTest {

    private static final BillerKey ELECTRO =
            new BillerKey("ELECTRO", "ELECTRICITY");

    private final SimulatedBillerCatalogPort catalog =
            new SimulatedBillerCatalogPort();

    @Test
    void resolveService_returnsTheConfiguredServiceId() {

        var info = catalog.resolveService(
                ELECTRO,
                Map.of("meterNumber", "M-1")
        );

        assertEquals(ELECTRO, info.biller());
        assertTrue(info.serviceId().toString()
                .startsWith("11111111"));
    }

    @Test
    void resolveService_missingRequiredField_isRejected() {

        assertThrows(
                com.paylink.paylink.payment.port.InvalidBillerInputException
                        .class,
                () -> catalog.resolveService(ELECTRO, Map.of())
        );
    }

    @Test
    void resolveService_blankRequiredField_isRejected() {

        assertThrows(
                com.paylink.paylink.payment.port.InvalidBillerInputException
                        .class,
                () -> catalog.resolveService(
                        ELECTRO,
                        Map.of("meterNumber", "  ")
                )
        );
    }

    @Test
    void resolveService_unknownBiller_isRejected() {

        assertThrows(
                com.paylink.paylink.payment.port.UnknownBillerServiceException
                        .class,
                () -> catalog.resolveService(
                        new BillerKey("UNKNOWN", "SERVICE"),
                        Map.of("meterNumber", "M-1")
                )
        );
    }
}
