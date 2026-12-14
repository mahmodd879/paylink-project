package com.paylink.paylink.payment;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Runs the status checks of UNKNOWN payments on a fixed delay (FR-13).
 * The next due time is stored in the payment row, so a restart does not
 * lose a retry.
 */
@Component
public class PaymentRetryJob {

    private final PaymentRetryService retryService;

    public PaymentRetryJob(PaymentRetryService retryService) {
        this.retryService = retryService;
    }

    @Scheduled(fixedDelayString = "${paylink.payment.retry-scan-ms:30000}")
    public void processDueRetries() {
        retryService.processDueRetries();
    }
}
