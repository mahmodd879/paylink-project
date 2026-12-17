package com.paylink.paylink.payment.adapter;

import com.paylink.paylink.payment.Payment;
import com.paylink.paylink.payment.PaymentRepository;
import com.paylink.paylink.payment.inquiry.BillInquiry;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.port.PaymentReconciliationPort;
import com.paylink.paylink.payment.port.PaymentReconciliationPort
        .PaymentReconciliationView;
import org.springframework.stereotype.Component;
import java.util.Objects;
import java.util.Optional;

@Component
public class PaymentReconciliationAdapter
        implements PaymentReconciliationPort {

    private final PaymentRepository paymentRepository;
    private final BillInquiryRepository inquiryRepository;

    public PaymentReconciliationAdapter(
            PaymentRepository paymentRepository,
            BillInquiryRepository inquiryRepository
    ) {
        this.paymentRepository = Objects.requireNonNull(
                paymentRepository,
                "paymentRepository"
        );
        this.inquiryRepository = Objects.requireNonNull(
                inquiryRepository,
                "inquiryRepository"
        );
    }

    @Override
    public Optional<PaymentReconciliationView> findByPaymentReference(
            String paymentReference
    ) {
        if (paymentReference == null || paymentReference.isBlank()) {
            throw new IllegalArgumentException(
                    "Payment reference cannot be blank"
            );
        }

        return paymentRepository.findByReference(paymentReference)
                .map(this::toView);
    }

    private PaymentReconciliationView toView(Payment payment) {
        BillInquiry inquiry = inquiryRepository.findById(
                payment.getBillInquiryId()
        ).orElseThrow(() -> new IllegalStateException(
                "Bill inquiry not found for payment "
                        + payment.getReference()
        ));

        return new PaymentReconciliationView(
                payment.getPaymentId(),
                payment.getReference(),
                inquiry.getBillerCode(),
                payment.getBillAmount(),
                payment.getState().name()
        );
    }
}