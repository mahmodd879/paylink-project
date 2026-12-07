package com.paylink.paylink.api;

import java.util.UUID;

public record RegisterCustomerResponse(UUID customerId, UUID walletId) {
}
