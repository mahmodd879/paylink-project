package com.paylink.paylink.payment.port;

import java.util.Objects;

/** Identifies one biller service, for example ElectroCo electricity. */
public record BillerKey(String billerCode, String serviceCode) {

    public BillerKey {
        Objects.requireNonNull(billerCode, "billerCode");
        Objects.requireNonNull(serviceCode, "serviceCode");

        if (billerCode.isBlank() || serviceCode.isBlank()) {
            throw new IllegalArgumentException(
                    "Biller and service codes cannot be blank"
            );
        }
    }
}
