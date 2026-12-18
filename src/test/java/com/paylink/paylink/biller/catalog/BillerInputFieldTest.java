package com.paylink.paylink.biller.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BillerInputFieldTest {
    @Test
    void storesInputFieldDetails() {
        BillerService service = createService();

        BillerInputField field = new BillerInputField(
                UUID.randomUUID(),
                service,
                "meter_number",
                "Meter number",
                "STRING",
                true,
                "\\d{6,12}"
        );

        assertEquals(service, field.getService());
        assertEquals("meter_number", field.getFieldName());
        assertEquals("Meter number", field.getLabel());
        assertEquals("STRING", field.getDataType());
        assertEquals(true, field.isRequired());
        assertEquals("\\d{6,12}", field.getValidationRegex());
    }

    @Test
    void rejectsInvalidValidationRegex() {
        BillerService service = createService();

        assertThrows(
                IllegalArgumentException.class,
                () -> new BillerInputField(
                        UUID.randomUUID(),
                        service,
                        "meter_number",
                        "Meter number",
                        "STRING",
                        true,
                        "["
                )
        );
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
}