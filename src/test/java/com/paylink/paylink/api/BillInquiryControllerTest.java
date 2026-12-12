package com.paylink.paylink.api;

import com.paylink.paylink.payment.inquiry.BillInquiryRequest;
import com.paylink.paylink.payment.inquiry.BillInquiryService;
import com.paylink.paylink.payment.inquiry.BillInquiryView;
import com.paylink.paylink.payment.inquiry.NoOutstandingBillException;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.BillerUnavailableException;
import com.paylink.paylink.payment.port.InvalidBillerInputException;
import com.paylink.paylink.payment.port.UnknownBillerServiceException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Standalone MockMvc: only the bill inquiry HTTP layer (FR-8). */
class BillInquiryControllerTest {

    private static final UUID CUSTOMER_ID = UUID.randomUUID();
    private static final BillerKey BILLER_KEY =
            new BillerKey("ELECTRO", "ELECTRICITY");
    private static final LocalDateTime EXPIRES_AT =
            LocalDateTime.of(2026, 12, 12, 10, 5);

    private final BillInquiryService service =
            mock(BillInquiryService.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new BillInquiryController(service))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    private static String inquiryJson() {
        return """
               {"customerId":"%s","billerCode":"ELECTRO",
                "serviceCode":"ELECTRICITY",
                "inputFields":{"meterNumber":"M-1"}}
               """.formatted(CUSTOMER_ID);
    }

    @Test
    void inquire_shouldReturn201WithTheAmountsAndExpiry() throws Exception {

        UUID inquiryId = UUID.randomUUID();

        when(service.inquire(any())).thenReturn(new BillInquiryView(
                inquiryId,
                BILLER_KEY,
                new BigDecimal("350.00"),
                new BigDecimal("2.50"),
                new BigDecimal("352.50"),
                EXPIRES_AT
        ));

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryJson()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inquiryId")
                        .value(inquiryId.toString()))
                .andExpect(jsonPath("$.billAmount").value(350.0))
                .andExpect(jsonPath("$.fee").value(2.5))
                .andExpect(jsonPath("$.total").value(352.5))
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.biller.billerCode")
                        .value("ELECTRO"));
    }

    @Test
    void inquire_shouldPassTheCustomerBillerAndInputsToTheService()
            throws Exception {

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryJson()))
                .andExpect(status().isCreated());

        ArgumentCaptor<BillInquiryRequest> request =
                ArgumentCaptor.forClass(BillInquiryRequest.class);

        verify(service).inquire(request.capture());

        assertEquals(CUSTOMER_ID, request.getValue().customerId());
        assertEquals(BILLER_KEY, request.getValue().biller());
        assertEquals(
                Map.of("meterNumber", "M-1"),
                request.getValue().inputFields()
        );
    }

    @Test
    void inquire_missingCustomer_shouldReturn400WithoutCallingService()
            throws Exception {

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"billerCode":"ELECTRO",
                                  "serviceCode":"ELECTRICITY",
                                  "inputFields":{"meterNumber":"M-1"}}
                                 """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void inquire_missingBillerCode_shouldReturn400WithoutCallingService()
            throws Exception {

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"customerId":"%s",
                                  "serviceCode":"ELECTRICITY",
                                  "inputFields":{"meterNumber":"M-1"}}
                                 """.formatted(CUSTOMER_ID)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void inquire_missingInputFields_shouldReturn400WithoutCallingService()
            throws Exception {

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"customerId":"%s","billerCode":"ELECTRO",
                                  "serviceCode":"ELECTRICITY"}
                                 """.formatted(CUSTOMER_ID)))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }

    @Test
    void inquire_invalidFields_shouldReturn400WithTheReason()
            throws Exception {

        when(service.inquire(any())).thenThrow(
                new InvalidBillerInputException(
                        "Meter number is required"));

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryJson()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("Meter number is required"));
    }

    @Test
    void inquire_unknownBillerService_shouldReturn404() throws Exception {

        when(service.inquire(any())).thenThrow(
                new UnknownBillerServiceException("Unknown service"));

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryJson()))
                .andExpect(status().isNotFound());
    }

    @Test
    void inquire_noOutstandingBill_shouldReturn422() throws Exception {

        when(service.inquire(any())).thenThrow(
                new NoOutstandingBillException("No outstanding bill"));

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryJson()))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message")
                        .value("No outstanding bill"));
    }

    @Test
    void inquire_billerTimeout_shouldReturn504() throws Exception {

        when(service.inquire(any())).thenThrow(
                new BillerTimeoutException("Biller did not answer"));

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryJson()))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.message")
                        .value("Biller did not answer"));
    }

    @Test
    void inquire_billerUnavailable_shouldReturn503() throws Exception {

        when(service.inquire(any())).thenThrow(
                new BillerUnavailableException("Biller returned an error"));

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inquiryJson()))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void inquire_malformedBody_shouldReturn400() throws Exception {

        mvc.perform(post("/api/v1/bill-inquiries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}
