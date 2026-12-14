package com.paylink.paylink.api;

import com.paylink.paylink.payment.IdempotencyConflictException;
import com.paylink.paylink.payment.IdempotencyExpiredException;
import com.paylink.paylink.payment.InquiryNotPayableException;
import com.paylink.paylink.payment.PaymentDetailView;
import com.paylink.paylink.payment.PaymentHistoryEntry;
import com.paylink.paylink.payment.PaymentNotRetryableException;
import com.paylink.paylink.payment.PaymentQueryService;
import com.paylink.paylink.payment.PaymentRequest;
import com.paylink.paylink.payment.PaymentRetryService;
import com.paylink.paylink.payment.PaymentService;
import com.paylink.paylink.payment.PaymentState;
import com.paylink.paylink.payment.PaymentSummary;
import com.paylink.paylink.payment.PaymentView;
import com.paylink.paylink.payment.port.BillerKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Standalone MockMvc: only the payment HTTP layer (FR-9, FR-10, FR-20). */
class PaymentControllerTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final UUID WALLET_ID = UUID.randomUUID();
    private static final UUID INQUIRY_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();
    private static final String REFERENCE = "PAY-123";
    private static final String IDEMPOTENCY_KEY = "idem-1";
    private static final LocalDateTime CREATED_AT =
            LocalDateTime.of(2026, 12, 12, 10, 0);

    private final PaymentService paymentService =
            mock(PaymentService.class);
    private final PaymentQueryService queryService =
            mock(PaymentQueryService.class);
    private final PaymentRetryService retryService =
            mock(PaymentRetryService.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new PaymentController(
                        paymentService,
                        queryService,
                        retryService
                ))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static String paymentJson() {
        return """
               {"customerId":"%s","walletId":"%s","inquiryId":"%s",
                "billerCode":"ELECTRO","serviceCode":"ELECTRICITY"}
               """.formatted(CUSTOMER_ID, WALLET_ID, INQUIRY_ID);
    }

    private static PaymentView paymentView() {
        return new PaymentView(
                PAYMENT_ID,
                REFERENCE,
                PaymentState.COMPLETED,
                new BigDecimal("350.00"),
                new BigDecimal("2.50"),
                new BigDecimal("352.50"),
                null,
                "BILLER-1",
                CREATED_AT
        );
    }

    @Test
    void pay_shouldReturn201WithThePaymentView() throws Exception {

        when(paymentService.pay(any())).thenReturn(paymentView());

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentId")
                        .value(PAYMENT_ID.toString()))
                .andExpect(jsonPath("$.reference").value(REFERENCE))
                .andExpect(jsonPath("$.state").value("COMPLETED"))
                .andExpect(jsonPath("$.totalAmount").value(352.5));
    }

    @Test
    void pay_shouldTakeTheIdempotencyKeyFromTheHeader() throws Exception {

        when(paymentService.pay(any())).thenReturn(paymentView());

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson()))
                .andExpect(status().isCreated());

        ArgumentCaptor<PaymentRequest> request =
                ArgumentCaptor.forClass(PaymentRequest.class);

        verify(paymentService).pay(request.capture());

        assertEquals(CUSTOMER_ID, request.getValue().customerId());
        assertEquals(WALLET_ID, request.getValue().walletId());
        assertEquals(INQUIRY_ID, request.getValue().inquiryId());
        assertEquals(IDEMPOTENCY_KEY,
                request.getValue().idempotencyKey());
        assertEquals(
                new BillerKey("ELECTRO", "ELECTRICITY"),
                request.getValue().biller()
        );
        assertNull(request.getValue().agentId());
    }

    @Test
    void pay_missingIdempotencyKey_shouldReturn400()
            throws Exception {

        mvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(paymentService);
    }

    @Test
    void pay_blankIdempotencyKey_shouldReturn400() throws Exception {

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", "  ")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson()))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(paymentService);
    }

    @Test
    void pay_missingInquiry_shouldReturn400() throws Exception {

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"customerId":"%s","walletId":"%s",
                                  "billerCode":"ELECTRO",
                                  "serviceCode":"ELECTRICITY"}
                                 """.formatted(CUSTOMER_ID, WALLET_ID)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(paymentService);
    }

    @Test
    void pay_reusedKeyForAnotherRequest_shouldReturn409()
            throws Exception {

        when(paymentService.pay(any())).thenThrow(
                new IdempotencyConflictException(
                        "Idempotency key was already used"));

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson()))
                .andExpect(status().isConflict());
    }

    @Test
    void pay_expiredIdempotencyKey_shouldReturn409() throws Exception {

        when(paymentService.pay(any())).thenThrow(
                new IdempotencyExpiredException(
                        "Idempotency key has expired"));

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Idempotency key has expired"));
    }

    @Test
    void pay_expiredOrUsedInquiry_shouldReturn422() throws Exception {

        when(paymentService.pay(any())).thenThrow(
                new InquiryNotPayableException(
                        "Bill inquiry has expired"));

        mvc.perform(post("/api/v1/payments")
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(paymentJson()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message")
                        .value("Bill inquiry has expired"));
    }

    @Test
    void findByReference_shouldReturnThePaymentAndItsHistory()
            throws Exception {

        PaymentDetailView detail = new PaymentDetailView(
                paymentView(),
                List.of(
                        new PaymentHistoryEntry(
                                null,
                                PaymentState.INITIATED,
                                "Payment initiated",
                                "SYSTEM",
                                CREATED_AT
                        ),
                        new PaymentHistoryEntry(
                                PaymentState.INITIATED,
                                PaymentState.COMPLETED,
                                "Biller confirmed payment",
                                "SYSTEM",
                                CREATED_AT.plusMinutes(1)
                        )
                )
        );

        when(queryService.findByReference(REFERENCE)).thenReturn(detail);

        mvc.perform(get("/api/v1/payments/" + REFERENCE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.reference")
                        .value(REFERENCE))
                .andExpect(jsonPath("$.payment.state")
                        .value("COMPLETED"))
                .andExpect(jsonPath("$.history.length()").value(2))
                .andExpect(jsonPath("$.history[0].toStatus")
                        .value("INITIATED"))
                .andExpect(jsonPath("$.history[1].toStatus")
                        .value("COMPLETED"));
    }

    @Test
    void findByReference_unknownReference_shouldReturn404()
            throws Exception {

        when(queryService.findByReference("PAY-404")).thenThrow(
                new IllegalArgumentException(
                        "Payment not found: PAY-404"));

        mvc.perform(get("/api/v1/payments/PAY-404"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message")
                        .value("Payment not found: PAY-404"));
    }

    @Test
    void listByCustomer_shouldReturnTheCustomerPayments()
            throws Exception {

        PaymentSummary summary = new PaymentSummary(
                PAYMENT_ID,
                REFERENCE,
                PaymentState.COMPLETED,
                new BigDecimal("350.00"),
                new BigDecimal("2.50"),
                new BigDecimal("352.50"),
                CREATED_AT
        );

        when(queryService.listByCustomer(CUSTOMER_ID))
                .thenReturn(List.of(summary));

        mvc.perform(get("/api/v1/payments")
                        .param("customerId", CUSTOMER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reference")
                        .value(REFERENCE))
                .andExpect(jsonPath("$[0].state")
                        .value("COMPLETED"))
                .andExpect(jsonPath("$[0].totalAmount").value(352.5));
    }

    @Test
    void listByCustomer_withoutPayments_shouldReturnAnEmptyList()
            throws Exception {

        when(queryService.listByCustomer(CUSTOMER_ID))
                .thenReturn(List.of());

        mvc.perform(get("/api/v1/payments")
                        .param("customerId", CUSTOMER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void listByCustomer_missingCustomerId_shouldReturn400()
            throws Exception {

        mvc.perform(get("/api/v1/payments"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(queryService);
    }

    @Test
    void retry_unknownPayment_shouldReturnTheResolvedPayment()
            throws Exception {

        when(retryService.retry(PAYMENT_ID)).thenReturn(paymentView());

        mvc.perform(post("/api/v1/payments/" + PAYMENT_ID + "/retry"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentId")
                        .value(PAYMENT_ID.toString()))
                .andExpect(jsonPath("$.state").value("COMPLETED"));
    }

    @Test
    void retry_nonRetryablePayment_shouldReturn409() throws Exception {

        when(retryService.retry(PAYMENT_ID)).thenThrow(
                new PaymentNotRetryableException(
                        "No retry attempts left"));

        mvc.perform(post("/api/v1/payments/" + PAYMENT_ID + "/retry"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("No retry attempts left"));
    }

    @Test
    void history_shouldReturnTheTimelineOfThePayment() throws Exception {

        PaymentHistoryEntry entry = new PaymentHistoryEntry(
                PaymentState.INITIATED,
                PaymentState.FUNDS_HELD,
                "Funds held",
                "SYSTEM",
                CREATED_AT
        );

        when(queryService.historyOf(REFERENCE))
                .thenReturn(List.of(entry));

        mvc.perform(get("/api/v1/payments/{reference}/history", REFERENCE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fromStatus")
                        .value("INITIATED"))
                .andExpect(jsonPath("$[0].toStatus")
                        .value("FUNDS_HELD"))
                .andExpect(jsonPath("$[0].reason").value("Funds held"));
    }

    @Test
    void listUnresolved_shouldReturnTheUnknownPayments() throws Exception {

        PaymentSummary summary = new PaymentSummary(
                PAYMENT_ID,
                REFERENCE,
                PaymentState.UNKNOWN,
                new BigDecimal("350.00"),
                new BigDecimal("2.50"),
                new BigDecimal("352.50"),
                CREATED_AT
        );

        when(queryService.listUnresolved()).thenReturn(List.of(summary));

        mvc.perform(get("/api/v1/payments/unresolved"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reference").value(REFERENCE))
                .andExpect(jsonPath("$[0].state").value("UNKNOWN"));
    }
}
