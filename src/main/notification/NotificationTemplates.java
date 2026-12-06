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
}
