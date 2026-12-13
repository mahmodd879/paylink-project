package com.paylink.paylink.payment.inquiry;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BillInquiryTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID SERVICE_ID = UUID.randomUUID();
    private static final String BILLER_CODE = "ELECTRO";
    private static final String PROVIDER_REFERENCE = "PROV-1";
    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 10, 10, 0);
    private static final LocalDateTime EXPIRES_AT =
            LocalDateTime.of(2026, 12, 10, 10, 5);

    private BillInquiry inquiry() {
        return new BillInquiry(
                UUID.randomUUID(),
                CUSTOMER_ID,
                SERVICE_ID,
                BILLER_CODE,
                Map.of("meter", "123"),
                new BillAmounts(
                        new BigDecimal("200.00"),
                        new BigDecimal("5.00"),
                        new BigDecimal("205.00")
                ),
                PROVIDER_REFERENCE,
                CREATED_AT,
                EXPIRES_AT
        );
    }

    @Test
    void create_startsActive() {

        BillInquiry inquiry = inquiry();

        assertEquals(BillInquiryStatus.ACTIVE, inquiry.getStatus());
        assertEquals(CUSTOMER_ID, inquiry.getCustomerId());
        assertEquals(SERVICE_ID, inquiry.getServiceId());
        assertEquals(BILLER_CODE, inquiry.getBillerCode());
        assertEquals(PROVIDER_REFERENCE, inquiry.getProviderReference());
        assertEquals(0, new BigDecimal("205.00")
                .compareTo(inquiry.getTotalAmount()));
    }

    @Test
    void expiryMustBeAfterCreation() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new BillInquiry(
                        UUID.randomUUID(),
                        CUSTOMER_ID,
                        SERVICE_ID,
                        BILLER_CODE,
                        Map.of("meter", "123"),
                        new BillAmounts(
                                new BigDecimal("200.00"),
                                new BigDecimal("5.00"),
                                new BigDecimal("205.00")
                        ),
                        PROVIDER_REFERENCE,
                        CREATED_AT,
                        CREATED_AT
                )
        );
    }

    @Test
    void inputValuesAreDefensivelyCopied() {

        Map<String, String> mutableInput = new HashMap<>();
        mutableInput.put("meter", "123");

        BillInquiry inquiry = new BillInquiry(
                UUID.randomUUID(),
                CUSTOMER_ID,
                SERVICE_ID,
                BILLER_CODE,
                mutableInput,
                new BillAmounts(
                        new BigDecimal("200.00"),
                        new BigDecimal("5.00"),
                        new BigDecimal("205.00")
                ),
                PROVIDER_REFERENCE,
                CREATED_AT,
                EXPIRES_AT
        );

        mutableInput.put("meter", "999");

        assertEquals("123", inquiry.getInputValues().get("meter"));
    }

    @Test
    void markUsed_changesStatus() {

        BillInquiry inquiry = inquiry();
        inquiry.markUsed();

        assertEquals(BillInquiryStatus.USED, inquiry.getStatus());
    }

    @Test
    void markExpired_changesStatus() {

        BillInquiry inquiry = inquiry();
        inquiry.markExpired();

        assertEquals(BillInquiryStatus.EXPIRED, inquiry.getStatus());
    }

    @Test
    void resolvingTwiceIsRejected() {

        BillInquiry inquiry = inquiry();
        inquiry.markUsed();

        assertThrows(IllegalStateException.class, inquiry::markUsed);
    }

    @Test
    void isExpiredAt_usesInclusiveExpiry() {

        BillInquiry inquiry = inquiry();

        assertFalse(inquiry.isExpiredAt(EXPIRES_AT.minusSeconds(1)));
        assertTrue(inquiry.isExpiredAt(EXPIRES_AT));
        assertTrue(inquiry.isExpiredAt(EXPIRES_AT.plusSeconds(1)));
    }
}
