package com.paylink.paylink.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.paylink.paylink.payment.inquiry.BillAmounts;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PaymentReconciliationCandidateQueryTest {

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private BillInquiryRepository inquiryRepository;

   @Test
void findsPaymentCandidateForBillerAndSettlementDay() {
    LocalDate settlementDate = LocalDate.of(2026, 12, 16);

    UUID customerId =
            UUID.fromString("00000000-0000-0000-0000-000000000001");
    UUID walletId =
            UUID.fromString("00000000-0000-0000-0000-000000000002");
    UUID serviceId =
            UUID.fromString("00000000-0000-0000-0000-000000000003");
    UUID inquiryId =
            UUID.fromString("00000000-0000-0000-0000-000000000004");
    UUID paymentId =
            UUID.fromString("00000000-0000-0000-0000-000000000005");
    UUID failedInquiryId =
            UUID.fromString("00000000-0000-0000-0000-000000000006");
    UUID failedPaymentId =
            UUID.fromString("00000000-0000-0000-0000-000000000007");

    BillAmounts amounts = new BillAmounts(
            new BigDecimal("352.50"),
            new BigDecimal("0.00"),
            new BigDecimal("352.50")
    );

    BillInquiry inquiry = new BillInquiry(
            inquiryId,
            customerId,
            serviceId,
            "ELEC-01",
            Map.of("account", "12345"),
            amounts,
            "PROVIDER-REF-001",
            settlementDate.atTime(9, 0),
            settlementDate.atTime(9, 5)
    );
    inquiryRepository.saveAndFlush(inquiry);

    BillInquiry failedInquiry = new BillInquiry(
            failedInquiryId,
            customerId,
            serviceId,
            "ELEC-01",
            Map.of("account", "67890"),
            amounts,
            "PROVIDER-REF-002",
            settlementDate.atTime(10, 0),
            settlementDate.atTime(10, 5)
    );
    inquiryRepository.saveAndFlush(failedInquiry);

    Payment completedPayment = new Payment(
            paymentId,
            "PAY-RECON-001",
            "IDEMPOTENCY-001",
            "a".repeat(64),
            customerId,
            walletId,
            null,
            serviceId,
            inquiryId,
            amounts,
            settlementDate.atTime(9, 2)
    );
    completedPayment.markFundsHeld(
            UUID.randomUUID(),
            settlementDate.atTime(9, 2)
    );
    completedPayment.markSentToBiller(settlementDate.atTime(9, 3));
    completedPayment.markCompleted(
            "BILLER-REF-001",
            settlementDate.atTime(9, 4)
    );
    paymentRepository.saveAndFlush(completedPayment);

    Payment failedPayment = new Payment(
            failedPaymentId,
            "PAY-RECON-FAILED",
            "IDEMPOTENCY-FAILED",
            "b".repeat(64),
            customerId,
            walletId,
            null,
            serviceId,
            failedInquiryId,
            amounts,
            settlementDate.atTime(10, 2)
    );
    failedPayment.markFundsHeld(
            UUID.randomUUID(),
            settlementDate.atTime(10, 2)
    );
    failedPayment.markSentToBiller(settlementDate.atTime(10, 3));
    failedPayment.markFailed(
            "Biller declined",
            settlementDate.atTime(10, 4)
    );
    paymentRepository.saveAndFlush(failedPayment);

    List<PaymentReconciliationCandidate> candidates =
            paymentRepository.findReconciliationCandidates(
                    "ELEC-01",
                    settlementDate.atStartOfDay(),
                    settlementDate.plusDays(1).atStartOfDay()
            );

    assertEquals(1, candidates.size());

    PaymentReconciliationCandidate candidate = candidates.get(0);
    assertEquals(paymentId, candidate.paymentId());
    assertEquals("PAY-RECON-001", candidate.paymentReference());
    assertEquals("ELEC-01", candidate.billerCode());
    assertEquals(PaymentState.COMPLETED, candidate.paymentStatus());
    assertEquals(
            0,
            candidate.billAmount().compareTo(new BigDecimal("352.50"))
    );
}
}