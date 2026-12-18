package com.paylink.paylink.reconciliation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.StringReader;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementCsvParserTest {

    @Test
    void parsesHeaderAndSettlementRows() {
        String csv = "payment_reference,bill_amount\n"
                + "PAY-123,100.00\n"
                + "PAY-124,352.5\n";

        List<SettlementRecord> records =
                new SettlementCsvParser().parse(
                        new StringReader(csv),
                        "ELEC-01"
                );

        assertEquals(2, records.size());
        assertEquals("PAY-123", records.get(0).paymentReference());
        assertEquals("ELEC-01", records.get(0).billerCode());
        assertEquals(
                0,
                records.get(0).billAmount().compareTo(
                        new BigDecimal("100.00")
                )
        );
        assertEquals("PAY-124", records.get(1).paymentReference());
        assertEquals(
                0,
                records.get(1).billAmount().compareTo(
                        new BigDecimal("352.50")
                )
        );
    }
    @Test
void malformedAmountAbortsParsingAndReportsLineNumber() {
    String csv = "payment_reference,bill_amount\n"
            + "PAY-123,100.00\n"
            + "PAY-124,not-a-number\n";

    SettlementCsvParser.SettlementFileParsingException exception =
            assertThrows(
                    SettlementCsvParser.SettlementFileParsingException.class,
                    () -> new SettlementCsvParser().parse(
                            new StringReader(csv),
                            "ELEC-01"
                    )
            );

    assertTrue(exception.getMessage().contains("line 3"));
}
}