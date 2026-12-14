package com.paylink.paylink.settings;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConfigServiceTest {

    private final InMemorySettingStore store = new InMemorySettingStore();
    private final ConfigService config = new ConfigService(store);

    @Test
    void returnsStoredDecimalValue() {
        store.save("fee.fixed.amount", "2.50");

        assertEquals(new BigDecimal("2.50"), config.getDecimal("fee.fixed.amount"));
    }

    @Test
    void updateChangesTheValueForNextRead() {
        store.save("fee.fixed.amount", "2.50");

        config.updateDecimal("fee.fixed.amount", new BigDecimal("3.00"));

        assertEquals(new BigDecimal("3.00"), config.getDecimal("fee.fixed.amount"));
    }

    @Test
    void negativeValueIsRejectedAndOldValueRemains() {
        store.save("fee.fixed.amount", "2.50");

        try {
            config.updateDecimal("fee.fixed.amount", new BigDecimal("-1.00"));
        } catch (IllegalArgumentException expected) {
            // expected
        }

        assertEquals(new BigDecimal("2.50"), config.getDecimal("fee.fixed.amount"));
    }
}