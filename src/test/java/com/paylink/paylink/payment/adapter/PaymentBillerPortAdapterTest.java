package com.paylink.paylink.payment.adapter;

import com.paylink.paylink.biller.BillInquiryResult;
import com.paylink.paylink.biller.BillerAdapter;
import com.paylink.paylink.biller.BillerAdapterRegistry;
import com.paylink.paylink.biller.BillerCode;
import com.paylink.paylink.biller.BillerPaymentRequest;
import com.paylink.paylink.biller.BillerPaymentResult;
import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillStatusQuery;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.BillerUnavailableException;
import com.paylink.paylink.payment.port.InvalidBillerInputException;
import com.paylink.paylink.payment.port.UnknownBillerServiceException;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The bridge is the only place that knows both contracts: the payment
 * module's {@code BillerPort} and Mahmoud's {@code BillerAdapter}. These
 * tests pin the translation in both directions (Adapter pattern).
 */
class PaymentBillerPortAdapterTest {

    private static final BillerKey ELECTRO =
            new BillerKey("ELECTRO", "ELECTRICITY");
    private static final BillerKey AQUA =
            new BillerKey("AQUA", "WATER");
    private static final BillerKey TOPUP =
            new BillerKey("TOPUPNET", "MOBILE");
    private static final BillerKey NETCO =
            new BillerKey("NETCO", "INTERNET");
    private static final BigDecimal AMOUNT = new BigDecimal("150.00");

    private final RecordingAdapter electro =
            new RecordingAdapter(BillerCode.ELECTROCO);
    private final RecordingAdapter aqua =
            new RecordingAdapter(BillerCode.AQUACO);
    private final RecordingAdapter topup =
            new RecordingAdapter(BillerCode.TOPUPNET);
    private final PaymentBillerPortAdapter adapter =
            new PaymentBillerPortAdapter(new BillerAdapterRegistry(
                    List.of(electro, aqua, topup)
            ));

    @Test
    void inquire_mapsElectroAndReadsTheMeterNumber() {

        electro.respondToInquiryWith(bill(
                BillerCode.ELECTROCO, "M-1", "Mona", AMOUNT, true
        ));

        var result = adapter.inquire(new BillInquiryCommand(
                ELECTRO,
                Map.of("meterNumber", "M-1")
        ));

        assertEquals(List.of("M-1"), electro.inquiredAccounts());
        assertEquals("M-1", result.providerReference());
        assertEquals(ELECTRO, result.biller());
        assertEquals(0, AMOUNT.compareTo(result.billAmount()));
        assertEquals("Mona", result.customerName());
        assertNull(result.dueDate());
    }

    @Test
    void inquire_mapsAquaAndReadsTheCustomerNumber() {

        aqua.respondToInquiryWith(bill(
                BillerCode.AQUACO, "C-1", "Cairo Water", AMOUNT, true
        ));

        var result = adapter.inquire(new BillInquiryCommand(
                AQUA,
                Map.of("customerNumber", "C-1")
        ));

        assertEquals(List.of("C-1"), aqua.inquiredAccounts());
        assertEquals("C-1", result.providerReference());
    }

    @Test
    void inquire_mapsTopUpNetAndReadsTheMobileNumber() {

        topup.respondToInquiryWith(bill(
                BillerCode.TOPUPNET, "0100", "Vodafone", AMOUNT, true
        ));

        adapter.inquire(new BillInquiryCommand(
                TOPUP,
                Map.of("mobileNumber", "0100")
        ));

        assertEquals(List.of("0100"), topup.inquiredAccounts());
    }

    @Test
    void inquire_noOutstandingBill_returnsAZeroAmount() {

        electro.respondToInquiryWith(bill(
                BillerCode.ELECTROCO, "M-1", "Mona", AMOUNT, false
        ));

        var result = adapter.inquire(new BillInquiryCommand(
                ELECTRO,
                Map.of("meterNumber", "M-1")
        ));

        assertFalse(result.payable());
        assertEquals(0, BigDecimal.ZERO.compareTo(result.billAmount()));
    }

    @Test
    void inquire_unknownBiller_isRejected() {

        assertThrows(
                UnknownBillerServiceException.class,
                () -> adapter.inquire(new BillInquiryCommand(
                        NETCO,
                        Map.of("customerNumber", "C-9")
                ))
        );
    }

    @Test
    void inquire_missingAccount_refusesBeforeCallingTheBiller() {

        assertThrows(
                InvalidBillerInputException.class,
                () -> adapter.inquire(new BillInquiryCommand(
                        ELECTRO,
                        Map.of("wrongField", "M-1")
                ))
        );
        assertTrue(electro.inquiredAccounts().isEmpty());
    }

    @Test
    void inquire_networkFailure_isReportedAsUnavailable() {

        electro.failInquiryWith(new ResourceAccessException("connection refused"));

        assertThrows(
                BillerUnavailableException.class,
                () -> adapter.inquire(new BillInquiryCommand(
                        ELECTRO,
                        Map.of("meterNumber", "M-1")
                ))
        );
    }

    @Test
    void pay_sendsThePaymentReferenceTheAccountAndTheAmount() {

        adapter.pay(new BillPaymentCommand("M-1", ELECTRO, AMOUNT, "PAY-1"));

        BillerPaymentRequest request = electro.payments().get(0);
        assertEquals("PAY-1", request.paymentReference());
        assertEquals("M-1", request.subscriberAccount());
        assertEquals(0, AMOUNT.compareTo(request.amount()));
    }

    @Test
    void pay_success_returnsTheBillerTransactionId() {

        electro.respondToPaymentWith(BillerPaymentResult.succeeded("TX-9"));

        var result = adapter.pay(new BillPaymentCommand(
                "M-1", ELECTRO, AMOUNT, "PAY-1"
        ));

        assertEquals(BillPaymentStatus.SUCCESS, result.status());
        assertEquals("TX-9", result.providerReference());
    }

    @Test
    void pay_pending_staysUnknownAndKeepsTheTransactionId() {

        electro.respondToPaymentWith(BillerPaymentResult.pending("TX-9"));

        var result = adapter.pay(new BillPaymentCommand(
                "M-1", ELECTRO, AMOUNT, "PAY-1"
        ));

        assertEquals(BillPaymentStatus.UNKNOWN, result.status());
        assertEquals("TX-9", result.providerReference());
    }

    @Test
    void pay_failure_becomesRefusedWithTheBillerMessage() {

        electro.respondToPaymentWith(
                BillerPaymentResult.failed("E-1", "Meter blocked")
        );

        var result = adapter.pay(new BillPaymentCommand(
                "M-1", ELECTRO, AMOUNT, "PAY-1"
        ));

        assertEquals(BillPaymentStatus.REFUSED, result.status());
        assertEquals("Meter blocked", result.message());
    }

    @Test
    void pay_timeout_isReportedAsATimeout() {

        electro.respondToPaymentWith(BillerPaymentResult.timeout());

        assertThrows(
                BillerTimeoutException.class,
                () -> adapter.pay(new BillPaymentCommand(
                        "M-1", ELECTRO, AMOUNT, "PAY-1"
                ))
        );
    }

    @Test
    void pay_networkFailure_isReportedAsATimeout() {

        electro.failPaymentWith(new ResourceAccessException("read timed out"));

        assertThrows(
                BillerTimeoutException.class,
                () -> adapter.pay(new BillPaymentCommand(
                        "M-1", ELECTRO, AMOUNT, "PAY-1"
                ))
        );
    }

    @Test
    void queryStatus_mapsSuccessAndAsksByThePaymentReference() {

        electro.respondToStatusWith(BillerPaymentResult.succeeded("TX-9"));

        assertEquals(
                BillPaymentStatus.SUCCESS,
                adapter.queryStatus(new BillStatusQuery("ELECTRO", "PAY-1"))
        );
        assertEquals(List.of("PAY-1"), electro.queriedReferences());
    }

    @Test
    void queryStatus_pending_staysUnknown() {

        electro.respondToStatusWith(BillerPaymentResult.pending("TX-9"));

        assertEquals(
                BillPaymentStatus.UNKNOWN,
                adapter.queryStatus(new BillStatusQuery("ELECTRO", "PAY-1"))
        );
    }

    @Test
    void queryStatus_failure_isRefused() {

        electro.respondToStatusWith(
                BillerPaymentResult.failed("E-2", "Rejected")
        );

        assertEquals(
                BillPaymentStatus.REFUSED,
                adapter.queryStatus(new BillStatusQuery("ELECTRO", "PAY-1"))
        );
    }

    @Test
    void queryStatus_timeout_staysUnknown() {

        electro.respondToStatusWith(BillerPaymentResult.timeout());

        assertEquals(
                BillPaymentStatus.UNKNOWN,
                adapter.queryStatus(new BillStatusQuery("ELECTRO", "PAY-1"))
        );
    }

    @Test
    void queryStatus_networkFailure_staysUnknown() {

        electro.failStatusWith(new ResourceAccessException("read timed out"));

        assertEquals(
                BillPaymentStatus.UNKNOWN,
                adapter.queryStatus(new BillStatusQuery("ELECTRO", "PAY-1"))
        );
    }

    @Test
    void queryStatus_unknownBiller_isRejected() {

        assertThrows(
                UnknownBillerServiceException.class,
                () -> adapter.queryStatus(new BillStatusQuery("NETCO", "PAY-1"))
        );
    }

    private static BillInquiryResult bill(
            BillerCode code,
            String account,
            String name,
            BigDecimal amount,
            boolean due
    ) {
        return new BillInquiryResult(code, account, name, amount, due);
    }

    /** A scriptable stand-in for one biller adapter. */
    private static final class RecordingAdapter implements BillerAdapter {

        private final BillerCode code;
        private final List<String> inquiredAccounts = new ArrayList<>();
        private final List<BillerPaymentRequest> payments = new ArrayList<>();
        private final List<String> queriedReferences = new ArrayList<>();

        private BillInquiryResult inquiryResult;
        private BillerPaymentResult paymentResult =
                BillerPaymentResult.succeeded("TX-1");
        private BillerPaymentResult statusResult =
                BillerPaymentResult.succeeded("TX-1");
        private RuntimeException inquiryFailure;
        private RuntimeException paymentFailure;
        private RuntimeException statusFailure;

        private RecordingAdapter(BillerCode code) {
            this.code = code;
        }

        private RecordingAdapter respondToInquiryWith(BillInquiryResult result) {
            this.inquiryResult = result;
            return this;
        }

        private RecordingAdapter failInquiryWith(RuntimeException failure) {
            this.inquiryFailure = failure;
            return this;
        }

        private RecordingAdapter respondToPaymentWith(BillerPaymentResult result) {
            this.paymentResult = result;
            return this;
        }

        private RecordingAdapter failPaymentWith(RuntimeException failure) {
            this.paymentFailure = failure;
            return this;
        }

        private RecordingAdapter respondToStatusWith(BillerPaymentResult result) {
            this.statusResult = result;
            return this;
        }

        private RecordingAdapter failStatusWith(RuntimeException failure) {
            this.statusFailure = failure;
            return this;
        }

        private List<String> inquiredAccounts() {
            return List.copyOf(inquiredAccounts);
        }

        private List<BillerPaymentRequest> payments() {
            return List.copyOf(payments);
        }

        private List<String> queriedReferences() {
            return List.copyOf(queriedReferences);
        }

        @Override
        public BillerCode supportedBiller() {
            return code;
        }

        @Override
        public BillInquiryResult inquire(String subscriberAccount) {
            inquiredAccounts.add(subscriberAccount);

            if (inquiryFailure != null) {
                throw inquiryFailure;
            }

            if (inquiryResult == null) {
                throw new IllegalStateException("No inquiry scripted");
            }

            return inquiryResult;
        }

        @Override
        public BillerPaymentResult pay(BillerPaymentRequest request) {
            payments.add(request);

            if (paymentFailure != null) {
                throw paymentFailure;
            }

            return paymentResult;
        }

        @Override
        public BillerPaymentResult queryStatus(String paymentReference) {
            queriedReferences.add(paymentReference);

            if (statusFailure != null) {
                throw statusFailure;
            }

            return statusResult;
        }
    }
}
