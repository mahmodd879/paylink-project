package com.paylink.paylink.reconciliation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditLog;
import com.paylink.paylink.payment.Payment;
import com.paylink.paylink.payment.PaymentRepository;
import com.paylink.paylink.payment.PaymentState;
import com.paylink.paylink.payment.adapter.PaymentReconciliationAdapter;
import com.paylink.paylink.payment.inquiry.BillAmounts;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.wallet.BalanceBucket;
import com.paylink.paylink.wallet.LedgerEntry;
import com.paylink.paylink.wallet.LedgerEntryType;
import com.paylink.paylink.wallet.Wallet;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import({
        PaymentReconciliationAdapter.class,
        ReconciliationService.class
})
class ReconciliationFailedPaymentIntegrationTest {
    private static final LocalDate SETTLEMENT_DATE =
            LocalDate.of(2026, 12, 16);
    private static final String BILLER_CODE = "ELEC-01";
    private static final String PAYMENT_REFERENCE =
            "PAY-RECON-FAILED-001";

    @Autowired
    private ReconciliationService reconciliationService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void failedSettlementRequiresReviewWithoutChangingPaymentOrWallet() {
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        UUID inquiryId = UUID.randomUUID();
        UUID paymentId = UUID.randomUUID();

        BigDecimal billAmount = new BigDecimal("352.50");
        BillAmounts amounts = new BillAmounts(
                billAmount,
                new BigDecimal("0.00"),
                billAmount
        );

        BillInquiry inquiry = new BillInquiry(
                inquiryId,
                customerId,
                serviceId,
                BILLER_CODE,
                Map.of("account", "12345"),
                amounts,
                "PROVIDER-REF-FAILED-001",
                SETTLEMENT_DATE.atTime(9, 0),
                SETTLEMENT_DATE.atTime(9, 5)
        );
        entityManager.persist(inquiry);

        Payment failedPayment = new Payment(
                paymentId,
                PAYMENT_REFERENCE,
                "IDEMPOTENCY-RECON-FAILED-001",
                "c".repeat(64),
                customerId,
                walletId,
                null,
                serviceId,
                inquiryId,
                amounts,
                SETTLEMENT_DATE.atTime(9, 2)
        );
        failedPayment.markFundsHeld(
                UUID.randomUUID(),
                SETTLEMENT_DATE.atTime(9, 2)
        );
        failedPayment.markSentToBiller(SETTLEMENT_DATE.atTime(9, 3));
        failedPayment.markFailed(
                "Biller declined",
                SETTLEMENT_DATE.atTime(9, 4)
        );
        entityManager.persist(failedPayment);

        Wallet wallet = new Wallet(walletId, customerId, "EGP");
        UUID initialEntryId = UUID.randomUUID();
        LedgerEntry initialEntry = new LedgerEntry(
                initialEntryId,
                new BigDecimal("100.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null,
                null,
                null,
                "SYSTEM",
                "Initial balance for reconciliation test",
                null,
                SETTLEMENT_DATE.atTime(8, 0)
        );
        wallet.recordEntry(initialEntry);
        entityManager.persist(wallet);
        entityManager.persist(new AuditLog(
                UUID.randomUUID(),
                AuditActorType.SYSTEM,
                "SYSTEM",
                "WALLET_INITIAL_BALANCE_CREATED",
                "LEDGER_ENTRY",
                initialEntryId.toString(),
                initialEntry,
                "Initial balance for reconciliation test",
                Map.of("walletId", walletId.toString())
        ));

        entityManager.flush();

        StateSnapshot before = snapshot(walletId);
        assertEquals(PaymentState.FAILED, before.paymentState());
        assertEquals(
                0,
                new BigDecimal("100.00")
                        .compareTo(before.availableBalance())
        );
        assertEquals(
                0,
                BigDecimal.ZERO.compareTo(before.heldBalance())
        );
        assertEquals(1, before.ledgerEntries().size());

        ReconciliationReport report =
                reconciliationService.reconcileAndSave(
                        BILLER_CODE,
                        SETTLEMENT_DATE,
                        List.of(new SettlementRecord(
                                PAYMENT_REFERENCE,
                                BILLER_CODE,
                                billAmount
                        ))
                );

        assertEquals(1, report.items().size());
        ReconciliationItem item = report.items().get(0);
        assertEquals(paymentId, item.paymentId());
        assertEquals(
                ReconciliationDifferenceType.STATUS_MISMATCH,
                item.differenceType()
        );
        assertTrue(item.requiresManualReview());

        StateSnapshot after = snapshot(walletId);
        assertEquals(PaymentState.FAILED, after.paymentState());
        assertEquals(before.paymentState(), after.paymentState());
        assertEquals(
                0,
                before.availableBalance().compareTo(after.availableBalance())
        );
        assertEquals(
                0,
                before.heldBalance().compareTo(after.heldBalance())
        );
        assertEquals(before.ledgerEntries(), after.ledgerEntries());
    }

    private StateSnapshot snapshot(UUID walletId) {
        entityManager.flush();
        entityManager.clear();

        Payment payment = paymentRepository.findByReference(
                PAYMENT_REFERENCE
        ).orElseThrow();
        Wallet wallet = entityManager.find(Wallet.class, walletId);
        assertNotNull(wallet);

        List<Map<String, Object>> ledgerEntries =
                jdbcTemplate.queryForList(
                        """
                        SELECT id, payment_id, hold_id, topup_id,
                               entry_type, bucket, amount, created_by,
                               reason, adjustment_of_entry_id, created_at
                        FROM ledger_entry
                        WHERE wallet_id = ?
                        ORDER BY id
                        """,
                        walletId
                );

        return new StateSnapshot(
                payment.getState(),
                wallet.getAvailableBalance(),
                wallet.getHeldBalance(),
                List.copyOf(ledgerEntries)
        );
    }

    private record StateSnapshot(
            PaymentState paymentState,
            BigDecimal availableBalance,
            BigDecimal heldBalance,
            List<Map<String, Object>> ledgerEntries
    ) {}
}