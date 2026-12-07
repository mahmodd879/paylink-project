package com.paylink.paylink.api;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ConfirmTopUpRequest(@NotNull UUID agentId) {
}
