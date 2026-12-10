package com.paylink.paylink.payment.inquiry;

import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.InvalidBillerInputException;
import com.paylink.paylink.payment.port.fake.FakeBillerCatalogPort;
import com.paylink.paylink.payment.port.fake.FakeBillerPort;
import com.paylink.paylink.payment.port.fake.FakeFeePort;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class BillInquiryServiceImplTest {

    private final FakeBillerCatalogPort catalog =
            new FakeBillerCatalogPort();
    private final FakeBillerPort biller = new FakeBillerPort();
    private final FakeFeePort fees = new FakeFeePort();
    private final BillInquiryRepository repository =
            mock(BillInquiryRepository.class);
    private final Clock clock = Clock.fixed(
            Instant.parse("2026-12-10T10:00:00Z"),
            ZoneOffset.UTC
    );
    private final BillInquiryServiceImpl service =
            new BillInquiryServiceImpl(
                    catalog,
                    biller,
                    fees,
                    repository,
                    Duration.ofMinutes(5),
                    clock
            );

    private final BillerKey billerKey =
            new BillerKey("ELECTRO", "ELECTRICITY");
    private final UUID customerId = UUID.randomUUID();

    private BillInquiryRequest request() {
        return new BillInquiryRequest(
                customerId,
                billerKey,
                Map.of("meter", "123")
        );
    }

    private void respondWithBill(BigDecimal amount) {
        biller.respondToInquiryWith(new BillInquiryResult(
                "PROV-1",
                billerKey,
                amount,
                "Mariam",
                LocalDateTime.now(clock).plusDays(7)
        ));
    }

    @Test
    void inquire_savesInquiryWithFeeAndFiveMinuteExpiry() {

        BigDecimal billAmount = new BigDecimal("200.00");
        respondWithBill(billAmount);
        fees.withFee(new BigDecimal("5.00"));

        BillInquiryView view = service.inquire(request());

        assertEquals(0, billAmount.compareTo(view.billAmount()));
        assertEquals(0, new BigDecimal("5.00")
                .compareTo(view.fee()));
        assertEquals(0, new BigDecimal("205.00")
                .compareTo(view.total()));
        assertEquals(
                LocalDateTime.of(2026, 12, 10, 10, 5),
                view.expiresAt()
        );
        assertEquals(1, biller.inquiries().size());
        assertEquals(1, catalog.validatedInputs().size());

        ArgumentCaptor<BillInquiry> saved =
                ArgumentCaptor.forClass(BillInquiry.class);
        verify(repository).save(saved.capture());

        BillInquiry inquiry = saved.getValue();
        assertEquals(BillInquiryStatus.ACTIVE, inquiry.getStatus());
        assertEquals(customerId, inquiry.getCustomerId());
        assertEquals(catalog.serviceId(), inquiry.getServiceId());
        assertEquals("PROV-1", inquiry.getProviderReference());
        assertEquals(0, new BigDecimal("205.00")
                .compareTo(inquiry.getTotalAmount()));
        assertEquals(
                LocalDateTime.of(2026, 12, 10, 10, 5),
                inquiry.getExpiresAt()
        );
    }

    @Test
    void inquire_usesConfiguredValidity() {

        BillInquiryServiceImpl twoMinuteService =
                new BillInquiryServiceImpl(
                        catalog,
                        biller,
                        fees,
                        repository,
                        Duration.ofMinutes(2),
                        clock
                );

        respondWithBill(new BigDecimal("200.00"));
        fees.withFee(new BigDecimal("5.00"));

        BillInquiryView view = twoMinuteService.inquire(request());

        assertEquals(
                LocalDateTime.of(2026, 12, 10, 10, 2),
                view.expiresAt()
        );
    }

    @Test
    void inquire_billerTimeout_savesNothing() {

        biller.failInquiryWith(new BillerTimeoutException("timeout"));

        assertThrows(
                BillerTimeoutException.class,
                () -> service.inquire(request())
        );

        verify(repository, never()).save(any(BillInquiry.class));
    }

    @Test
    void inquire_noOutstandingBill_savesNothing() {

        respondWithBill(BigDecimal.ZERO);

        assertThrows(
                NoOutstandingBillException.class,
                () -> service.inquire(request())
        );

        verify(repository, never()).save(any(BillInquiry.class));
    }

    @Test
    void inquire_invalidInput_doesNotCallTheBiller() {

        catalog.failWith(
                new InvalidBillerInputException("meter is required")
        );

        assertThrows(
                InvalidBillerInputException.class,
                () -> service.inquire(request())
        );

        assertEquals(0, biller.inquiries().size());
        verify(repository, never()).save(any(BillInquiry.class));
    }

    @Test
    void inquire_feeFailure_savesNothing() {

        respondWithBill(new BigDecimal("200.00"));
        fees.failWith(new IllegalStateException("fee unavailable"));

        assertThrows(
                IllegalStateException.class,
                () -> service.inquire(request())
        );

        verify(repository, never()).save(any(BillInquiry.class));
    }
}
