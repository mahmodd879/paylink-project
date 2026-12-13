package com.paylink.paylink.api;

import com.paylink.paylink.payment.PaymentDetailView;
import com.paylink.paylink.payment.PaymentQueryService;
import com.paylink.paylink.payment.PaymentRequest;
import com.paylink.paylink.payment.PaymentService;
import com.paylink.paylink.payment.PaymentSummary;
import com.paylink.paylink.payment.PaymentView;
import com.paylink.paylink.payment.port.BillerKey;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Payments")
public class PaymentController {

    private static final String IDEMPOTENCY_HEADER = "Idempotency-Key";

    private final PaymentService paymentService;
    private final PaymentQueryService queryService;

    public PaymentController(
            PaymentService paymentService,
            PaymentQueryService queryService
    ) {
        this.paymentService = paymentService;
        this.queryService = queryService;
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Pay a bill from the wallet (FR-9, FR-10)",
            description = "Repeating the same Idempotency-Key replays the "
                    + "first result instead of charging twice.")
    public PaymentView pay(
            @RequestHeader(IDEMPOTENCY_HEADER) String idempotencyKey,
            @Valid @RequestBody CreatePaymentRequest request
    ) {
        return paymentService.pay(new PaymentRequest(
                request.customerId(),
                request.walletId(),
                request.agentId(),
                request.inquiryId(),
                new BillerKey(
                        request.billerCode(),
                        request.serviceCode()
                ),
                idempotencyKey
        ));
    }

    @GetMapping("/payments/{reference}")
    @Operation(summary = "Find a payment and its full history (FR-20)")
    public PaymentDetailView findByReference(
            @PathVariable String reference
    ) {
        return queryService.findByReference(reference);
    }

    @GetMapping("/payments")
    @Operation(summary = "List one customer's payments, newest first (FR-20)")
    public List<PaymentSummary> listByCustomer(
            @RequestParam UUID customerId
    ) {
        return queryService.listByCustomer(customerId);
    }
}
