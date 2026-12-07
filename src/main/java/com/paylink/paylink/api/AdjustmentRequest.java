package com.paylink.paylink.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AdjustmentRequest(
        @NotNull BigDecimal amount,
        @NotBlank @Size(max = 255) String reason,
        @NotBlank @Size(max = 50) String actor
) {
}
