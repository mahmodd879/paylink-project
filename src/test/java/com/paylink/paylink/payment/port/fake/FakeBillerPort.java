package com.paylink.paylink.payment.port.fake;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillStatusQuery;
import com.paylink.paylink.payment.port.BillerPort;

import java.util.ArrayList;
import java.util.List;

/**
 * Scriptable biller used by payment tests. Each call records the command it
 * received, so tests can assert the orchestration sent the right payload.
 */
public class FakeBillerPort implements BillerPort {

    private final List<BillInquiryCommand> inquiries = new ArrayList<>();
    private final List<BillPaymentCommand> payments = new ArrayList<>();
    private final List<BillStatusQuery> statusQueries = new ArrayList<>();

    private BillInquiryResult inquiryResult;
    private RuntimeException inquiryFailure;
    private BillPaymentResult paymentResult;
    private RuntimeException paymentFailure;
    private BillPaymentStatus statusResult = BillPaymentStatus.UNKNOWN;

    public FakeBillerPort respondToInquiryWith(BillInquiryResult result) {
        this.inquiryResult = result;
        return this;
    }

    public FakeBillerPort failInquiryWith(RuntimeException failure) {
        this.inquiryFailure = failure;
        return this;
    }

    public FakeBillerPort respondToPaymentWith(BillPaymentResult result) {
        this.paymentResult = result;
        return this;
    }

    public FakeBillerPort failPaymentWith(RuntimeException failure) {
        this.paymentFailure = failure;
        return this;
    }

    public FakeBillerPort respondToStatusWith(BillPaymentStatus status) {
        this.statusResult = status;
        return this;
    }

    @Override
    public BillInquiryResult inquire(BillInquiryCommand command) {
        inquiries.add(command);

        if (inquiryFailure != null) {
            throw inquiryFailure;
        }

        if (inquiryResult == null) {
            throw new IllegalStateException(
                    "Fake biller has no inquiry response configured"
            );
        }

        return inquiryResult;
    }

    @Override
    public BillPaymentResult pay(BillPaymentCommand command) {
        payments.add(command);

        if (paymentFailure != null) {
            throw paymentFailure;
        }

        if (paymentResult == null) {
            throw new IllegalStateException(
                    "Fake biller has no payment response configured"
            );
        }

        return paymentResult;
    }

    @Override
    public BillPaymentStatus queryStatus(BillStatusQuery query) {
        statusQueries.add(query);
        return statusResult;
    }

    public List<BillInquiryCommand> inquiries() {
        return List.copyOf(inquiries);
    }

    public List<BillPaymentCommand> payments() {
        return List.copyOf(payments);
    }

    public List<BillStatusQuery> statusQueries() {
        return List.copyOf(statusQueries);
    }
}
