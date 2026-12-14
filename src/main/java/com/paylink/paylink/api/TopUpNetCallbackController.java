package com.paylink.paylink.api;

import com.paylink.paylink.payment.BillerCallbackOutcome;
import com.paylink.paylink.payment.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/callbacks")
@Tag(name = "Biller Callbacks")
public class TopUpNetCallbackController {

  private static final Logger log = LoggerFactory.getLogger(TopUpNetCallbackController.class);

  private final PaymentService paymentService;

  public TopUpNetCallbackController(PaymentService paymentService) {
    this.paymentService = paymentService;
  }

  @PostMapping("/topupnet")
  @Operation(summary = "Receive asynchronous payment outcome webhook from TopUpNet (FR-14)")
  public TopUpNetCallbackResponse handleCallback(
      @Valid @RequestBody TopUpNetCallbackRequest request) {
    boolean success = "SUCCESS".equalsIgnoreCase(request.status());
    String failureReason = success ? null : formatFailureReason(request);

    BillerCallbackOutcome outcome =
        paymentService.applyBillerResult(
            request.paymentReference(),
            success,
            request.billerTransactionId(),
            failureReason);

    if (outcome == BillerCallbackOutcome.REJECTED) {
      log.warn(
          "Rejected TopUpNet callback for paymentReference={} status={}",
          request.paymentReference(),
          request.status());
    }

    return new TopUpNetCallbackResponse(request.paymentReference(), outcome.name());
  }

  private static String formatFailureReason(TopUpNetCallbackRequest request) {
    String code = request.errorCode();
    String msg = request.message();
    if (code != null && !code.isBlank() && msg != null && !msg.isBlank()) {
      return code + ": " + msg;
    }
    if (msg != null && !msg.isBlank()) {
      return msg;
    }
    if (code != null && !code.isBlank()) {
      return code;
    }
    return "TopUpNet reported failed status: " + request.status();
  }
}
