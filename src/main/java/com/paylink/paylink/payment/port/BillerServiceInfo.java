package com.paylink.paylink.payment.port;

import java.util.Objects;
import java.util.UUID;

/** The catalog entry that backs a biller service. */
public record BillerServiceInfo(UUID serviceId, BillerKey biller) {

    public BillerServiceInfo {
        Objects.requireNonNull(serviceId, "serviceId");
        Objects.requireNonNull(biller, "biller");
    }
}
