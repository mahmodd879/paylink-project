package com.paylink.paylink.payment.concurrency;

import com.paylink.paylink.payment.PaymentRepository;
import com.paylink.paylink.payment.PaymentRequest;
import com.paylink.paylink.payment.PaymentService;
import com.paylink.paylink.payment.PaymentState;
import com.paylink.paylink.payment.PaymentView;
import com.paylink.paylink.payment.adapter.simulated.SimulatedFraudPort;
import com.paylink.paylink.payment.inquiry.BillAmounts;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.inquiry.BillInquiryStatus;
import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerServiceInfo;
import com.paylink.paylink.payment.port.FraudPort;
import com.paylink.paylink.wallet.BalanceBucket;
import com.paylink.paylink.wallet.LedgerEntry;
import com.paylink.paylink.wallet.LedgerEntryType;
import com.paylink.paylink.wallet.Wallet;
import com.paylink.paylink.wallet.WalletBalances;
import com.paylink.paylink.wallet.WalletRepository;
import com.paylink.paylink.wallet.WalletService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hard case #4: two payments race for a wallet that only covers one of them.
 *
 * <p>The wallet owns the guarantee: {@code WalletRepository.findByIdForUpdate}
 * takes a pessimistic write lock, so the second payment waits, then sees the
 * money already reserved. Payment Processing must turn that refusal into a
 * REJECTED payment instead of an error, and must never leave the balance
 * negative or the losing inquiry consumed.</p>
 *
 * <p>This is a real transaction boundary test, so it runs against a database
 * (H2 in PostgreSQL mode) instead of the in-memory fakes.</p>
 */
@SpringBootTest
@Import(ConcurrentPaymentTest.SimulatedFraudConfiguration.class)
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:paylink_concurrency;"
                + "MODE=PostgreSQL;DB_CLOSE_DELAY=-1;"
                + "DATABASE_TO_LOWER=TRUE;LOCK_TIMEOUT=10000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class ConcurrentPaymentTest {

    private static final BillerKey ELECTRO =
            new BillerKey("ELECTRO", "ELECTRICITY");
    private static final BigDecimal BILL = new BigDecimal("100.00");
    private static final BigDecimal FEE = new BigDecimal("2.50");
    private static final BigDecimal TOTAL = new BigDecimal("102.50");
    private static final long WAIT_SECONDS = 20;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private WalletService walletService;

    @Autowired
    private BillerCatalogPort catalog;

    @Autowired
    private BillInquiryRepository inquiries;

    @Autowired
    private PaymentRepository payments;

    @Autowired
    private WalletRepository wallets;

    private final ExecutorService pool =
            Executors.newFixedThreadPool(2);

    @AfterEach
    void stopPool() {
        pool.shutdownNow();
    }

    @Test
    void twoPaymentsRaceForTheSameMoney_oneWinsAndOneIsRejected()
            throws Exception {

        UUID customerId = UUID.randomUUID();
        UUID walletId = walletWith(TOTAL);

        BillInquiry first = inquiryFor(customerId, "M-1", "SIM-1");
        BillInquiry second = inquiryFor(customerId, "M-2", "SIM-2");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);

        Future<PaymentView> firstPayment = payWhenReleased(
                request(customerId, walletId, first, "key-1"),
                ready,
                go
        );
        Future<PaymentView> secondPayment = payWhenReleased(
                request(customerId, walletId, second, "key-2"),
                ready,
                go
        );

        assertTrue(ready.await(WAIT_SECONDS, TimeUnit.SECONDS));
        go.countDown();

        List<PaymentView> results = List.of(
                firstPayment.get(WAIT_SECONDS, TimeUnit.SECONDS),
                secondPayment.get(WAIT_SECONDS, TimeUnit.SECONDS)
        );

        long completed = results.stream()
                .filter(view -> view.state() == PaymentState.COMPLETED)
                .count();
        long rejected = results.stream()
                .filter(view -> view.state() == PaymentState.REJECTED)
                .count();

        assertEquals(1, completed, "exactly one payment must succeed");
        assertEquals(1, rejected, "the other payment must be rejected");

        long stored = payments.findAll().stream()
                .filter(payment -> payment.getCustomerId().equals(customerId))
                .count();

        assertEquals(2, stored, "both attempts must be stored");

        String reason = results.stream()
                .filter(view -> view.state() == PaymentState.REJECTED)
                .findFirst()
                .map(PaymentView::failureReason)
                .orElseThrow();

        assertTrue(reason.contains("Insufficient"),
                () -> "unexpected reason: " + reason);

        WalletBalances balances = walletService.getBalances(walletId);

        assertTrue(balances.availableBalance().signum() >= 0,
                "available balance must never be negative");
        assertTrue(balances.heldBalance().signum() >= 0,
                "held balance must never be negative");
        assertEquals(0, balances.availableBalance()
                .compareTo(new BigDecimal("0.00")));
        assertEquals(0, balances.heldBalance()
                .compareTo(new BigDecimal("0.00")));
    }

    @Test
    void theLosingPayment_doesNotConsumeItsInquiry() throws Exception {

        UUID customerId = UUID.randomUUID();
        UUID walletId = walletWith(TOTAL);

        BillInquiry winner = inquiryFor(customerId, "M-3", "SIM-3");
        BillInquiry loser = inquiryFor(customerId, "M-4", "SIM-4");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);

        Future<PaymentView> firstPayment = payWhenReleased(
                request(customerId, walletId, winner, "key-3"),
                ready,
                go
        );
        Future<PaymentView> secondPayment = payWhenReleased(
                request(customerId, walletId, loser, "key-4"),
                ready,
                go
        );

        assertTrue(ready.await(WAIT_SECONDS, TimeUnit.SECONDS));
        go.countDown();

        PaymentView first = firstPayment.get(WAIT_SECONDS, TimeUnit.SECONDS);
        PaymentView second = secondPayment.get(WAIT_SECONDS, TimeUnit.SECONDS);

        BillInquiry paid = first.state() == PaymentState.COMPLETED
                ? winner
                : loser;
        BillInquiry refused = paid == winner ? loser : winner;

        assertEquals(
                BillInquiryStatus.USED,
                stored(paid).getStatus(),
                "the paid inquiry must be consumed"
        );
        assertEquals(
                BillInquiryStatus.ACTIVE,
                stored(refused).getStatus(),
                "the refused inquiry must stay payable"
        );
        assertEquals(PaymentState.REJECTED,
                first.state() == PaymentState.REJECTED
                        ? first.state()
                        : second.state());
    }

    private BillInquiry stored(BillInquiry inquiry) {
        return inquiries.findById(inquiry.getInquiryId()).orElseThrow();
    }

    private Future<PaymentView> payWhenReleased(
            PaymentRequest request,
            CountDownLatch ready,
            CountDownLatch go
    ) {
        return pool.submit(() -> {
            ready.countDown();
            assertTrue(go.await(WAIT_SECONDS, TimeUnit.SECONDS));

            return paymentService.pay(request);
        });
    }

    private PaymentRequest request(
            UUID customerId,
            UUID walletId,
            BillInquiry inquiry,
            String idempotencyKey
    ) {
        return new PaymentRequest(
                customerId,
                walletId,
                null,
                inquiry.getInquiryId(),
                ELECTRO,
                idempotencyKey
        );
    }

    private BillInquiry inquiryFor(
            UUID customerId,
            String meter,
            String providerReference
    ) {
        Map<String, String> input = Map.of("meterNumber", meter);
        BillerServiceInfo service = catalog.resolveService(ELECTRO, input);
        LocalDateTime now = LocalDateTime.now();

        return inquiries.save(new BillInquiry(
                UUID.randomUUID(),
                customerId,
                service.serviceId(),
                service.biller().billerCode(),
                input,
                new BillAmounts(BILL, FEE, TOTAL),
                providerReference,
                now,
                now.plusMinutes(5)
        ));
    }

    private UUID walletWith(BigDecimal amount) {

        UUID walletId = UUID.randomUUID();

        Wallet wallet = new Wallet(walletId, UUID.randomUUID(), "EGP");

        wallet.recordEntry(new LedgerEntry(
                UUID.randomUUID(),
                amount,
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null,
                null,
                null,
                "TEST",
                "Seed balance for the concurrency test",
                null,
                LocalDateTime.now()
        ));

        wallets.save(wallet);
        return walletId;
    }

    /**
     * This test owns wallet concurrency, not fraud. Keep the deterministic
     * simulated fraud port even when the real FraudService bean is present.
     */
    @TestConfiguration
    static class SimulatedFraudConfiguration {

        @Bean
        @Primary
        FraudPort simulatedFraudPort() {
            return new SimulatedFraudPort();
        }
    }
}
