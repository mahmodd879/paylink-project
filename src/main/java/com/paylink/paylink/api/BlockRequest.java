package com.paylink.paylink.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record BlockRequest(
        @NotNull UUID staffUserId,
        @NotBlank @Size(max = 255) String reason
) {
}
