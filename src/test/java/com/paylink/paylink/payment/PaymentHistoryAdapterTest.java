package com.paylink.paylink.payment;

import com.paylink.paylink.account.AccountHolder;
import com.paylink.paylink.account.AccountHolderRepository;
import com.paylink.paylink.account.HolderType;
import com.paylink.paylink.payment.inquiry.BillAmounts;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.wallet.Wallet;
import com.paylink.paylink.wallet.WalletRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PaymentHistoryAdapterTest {

    private static final Instant NOW = Instant.parse("2026-12-16T12:00:00Z");
    private static final LocalDateTime NOW_LOCAL = LocalDateTime.of(2026, 12, 16, 12, 0);

    @Autowired
    private PaymentRepository payments;

    @Autowired
    private AccountHolderRepository accountHolders;

    @Autowired
    private WalletRepository wallets;

    @Autowired
    private BillInquiryRepository inquiries;

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final UUID customer = UUID.randomUUID();
    private UUID walletId;

    @BeforeEach
    void setUp() {
        AccountHolder holder = accountHolders.saveAndFlush(
                new AccountHolder(UUID.randomUUID(), HolderType.CUSTOMER, "Test Customer", "01000000000"));
        walletId = wallets.saveAndFlush(new Wallet(UUID.randomUUID(), holder.getAccountHolderId(), "EGP"))
                .getWalletId();
    }

    private PaymentHistoryAdapter adapter() {
        return new PaymentHistoryAdapter(payments, clock);
    }

    private UUID inquiryId(UUID customerId, BigDecimal total) {
        BillInquiry inquiry = new BillInquiry(
                UUID.randomUUID(),
                customerId,
                UUID.randomUUID(),
                "ELECTROCO",
                Map.of("meter", "123"),
                new BillAmounts(total, BigDecimal.ZERO, total),
                "PR-" + UUID.randomUUID(),
                NOW_LOCAL.minusMinutes(1),
                NOW_LOCAL.plusMinutes(5));
        return inquiries.saveAndFlush(inquiry).getInquiryId();
    }

    private Payment payment(UUID customerId, String total, LocalDateTime createdAt) {
        BigDecimal t = new BigDecimal(total);
        return payments.saveAndFlush(new Payment(
                UUID.randomUUID(), "PAY-" + UUID.randomUUID(),
                UUID.randomUUID().toString(), "hash",
                customerId, walletId, null,
                UUID.randomUUID(), inquiryId(customerId, t),
                new BillAmounts(t, BigDecimal.ZERO, t), createdAt));
    }

    @Test
    void sumTodayCountsInFlightPaymentsButNotInitiatedOrRejected() {
        Payment held = payment(customer, "100.00", NOW_LOCAL.minusHours(1));
        held.markFundsHeld(UUID.randomUUID(), NOW_LOCAL);
        payments.saveAndFlush(held);

        Payment rejected = payment(customer, "50.00", NOW_LOCAL.minusHours(1));
        rejected.reject("no", NOW_LOCAL);
        payments.saveAndFlush(rejected);

        payment(customer, "999.00", NOW_LOCAL); // INITIATED = the payment being checked

        assertEquals(0, new BigDecimal("100.00").compareTo(adapter().sumToday(customer)));
    }

    @Test
    void sumTodayIgnoresYesterdayAndOtherCustomers() {
        Payment old = payment(customer, "70.00", NOW_LOCAL.minusDays(1));
        old.markFundsHeld(UUID.randomUUID(), NOW_LOCAL);
        payments.saveAndFlush(old);

        Payment other = payment(UUID.randomUUID(), "80.00", NOW_LOCAL.minusHours(1));
        other.markFundsHeld(UUID.randomUUID(), NOW_LOCAL);
        payments.saveAndFlush(other);

        assertEquals(0, BigDecimal.ZERO.compareTo(adapter().sumToday(customer)));
    }

    @Test
    void countSinceIncludesEveryPaymentInTheWindow() {
        payment(customer, "10.00", NOW_LOCAL.minusSeconds(30));
        payment(customer, "10.00", NOW_LOCAL.minusSeconds(10));
        payment(customer, "10.00", NOW_LOCAL.minusMinutes(5)); // outside the window
        payment(UUID.randomUUID(), "10.00", NOW_LOCAL.minusSeconds(5)); // other customer

        assertEquals(2, adapter().countSince(customer, NOW.minusSeconds(60)));
    }
}