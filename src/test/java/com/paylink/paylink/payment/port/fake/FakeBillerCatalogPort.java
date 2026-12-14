package com.paylink.paylink.payment.port.fake;

import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerServiceInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Scriptable biller catalog used by payment tests. */
public class FakeBillerCatalogPort implements BillerCatalogPort {

    private final List<Map<String, String>> validatedInputs =
            new ArrayList<>();

    private UUID serviceId = UUID.randomUUID();
    private RuntimeException failure;

    public FakeBillerCatalogPort withServiceId(UUID serviceId) {
        this.serviceId = serviceId;
        return this;
    }

    public FakeBillerCatalogPort failWith(RuntimeException failure) {
        this.failure = failure;
        return this;
    }

    public UUID serviceId() {
        return serviceId;
    }

    public List<Map<String, String>> validatedInputs() {
        return List.copyOf(validatedInputs);
    }

    @Override
    public BillerServiceInfo resolveService(
            BillerKey biller,
            Map<String, String> inputFields
    ) {
        validatedInputs.add(Map.copyOf(inputFields));

        if (failure != null) {
            throw failure;
        }

        return new BillerServiceInfo(serviceId, biller);
    }
}
