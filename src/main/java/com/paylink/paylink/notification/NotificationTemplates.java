package com.paylink.paylink.notification;

import java.math.BigDecimal;

public final class NotificationTemplates {

    private static final int MAX_REASON = 200;

    private NotificationTemplates() {
    }

    public static String completed(String reference, BigDecimal amount) {
        return "Your payment " + reference + " of "
                + amount.toPlainString()
                + " EGP was completed successfully.";
    }

    public static String failed(
            String reference,
            BigDecimal amount,
            String reason
    ) {
        String safeReason = reason == null || reason.isBlank()
                ? "unknown reason"
                : reason.length() > MAX_REASON
                ? reason.substring(0, MAX_REASON)
                : reason;

        return "Your payment " + reference + " of "
                + amount.toPlainString()
                + " EGP failed: " + safeReason
                + ". The held funds have been released to your wallet.";
    }

    /**
     * Used while the biller has not confirmed the outcome yet. The money is
     * still held, so the message must not promise success or failure
     * (FR-13, FR-14).
     */
    public static String unknown(String reference, BigDecimal amount) {
        return "Your payment " + reference + " of "
                + amount.toPlainString()
                + " EGP is still being processed. The funds are held while "
                + "we confirm the outcome with the biller.";
    }
}
