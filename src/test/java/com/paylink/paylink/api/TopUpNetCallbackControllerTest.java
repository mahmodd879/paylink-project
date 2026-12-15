package com.paylink.paylink.api;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.paylink.payment.BillerCallbackOutcome;
import com.paylink.paylink.payment.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TopUpNetCallbackController.class)
class TopUpNetCallbackControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private PaymentService paymentService;

  @Test
  void shouldApplySuccessfulTopUpNetCallback() throws Exception {
    when(paymentService.applyBillerResult("PAY-123", true, "TOP-999", null))
        .thenReturn(BillerCallbackOutcome.APPLIED);

    mockMvc
        .perform(
            post("/api/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "paymentReference": "PAY-123",
                      "billerTransactionId": "TOP-999",
                      "status": "SUCCESS",
                      "message": "Top-up completed"
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.paymentReference").value("PAY-123"))
        .andExpect(jsonPath("$.outcome").value("APPLIED"));

    verify(paymentService).applyBillerResult("PAY-123", true, "TOP-999", null);
  }

  @Test
  void shouldApplyFailedTopUpNetCallbackWithFormattedReason() throws Exception {
    when(paymentService.applyBillerResult(
            "PAY-124", false, "TOP-888", "TOPUP_FAILED: Top-up rejected by carrier"))
        .thenReturn(BillerCallbackOutcome.APPLIED);

    mockMvc
        .perform(
            post("/api/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "paymentReference": "PAY-124",
                      "billerTransactionId": "TOP-888",
                      "status": "FAILED",
                      "errorCode": "TOPUP_FAILED",
                      "message": "Top-up rejected by carrier"
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.outcome").value("APPLIED"));
  }

  @Test
  void shouldReturnDuplicateIgnoredWhenCallbackIsReplayed() throws Exception {
    when(paymentService.applyBillerResult("PAY-123", true, "TOP-999", null))
        .thenReturn(BillerCallbackOutcome.DUPLICATE_IGNORED);

    mockMvc
        .perform(
            post("/api/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "paymentReference": "PAY-123",
                      "billerTransactionId": "TOP-999",
                      "status": "SUCCESS"
                    }
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.outcome").value("DUPLICATE_IGNORED"));
  }

  @Test
  void shouldRejectInvalidPayloadWithBlankPaymentReference() throws Exception {
    mockMvc
        .perform(
            post("/api/callbacks/topupnet")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "paymentReference": "",
                      "status": "SUCCESS"
                    }
                    """))
        .andExpect(status().isBadRequest());
  }
}
