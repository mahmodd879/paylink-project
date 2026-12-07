package com.paylink.paylink.api;

import java.time.Instant;

/** The one error shape every endpoint returns. */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path
) {
}
