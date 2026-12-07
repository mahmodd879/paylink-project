package com.paylink.paylink.api;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record StaffActionRequest(@NotNull UUID staffUserId) {
}
