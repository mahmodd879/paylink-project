package com.paylink.paylink.api;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/** The min/max limits are checked by the service (Q-04, configurable). */
public record CardTopUpRequest(
        @NotNull @Positive @Digits(integer = 17, fraction = 2)
        BigDecimal amount
) {
}
