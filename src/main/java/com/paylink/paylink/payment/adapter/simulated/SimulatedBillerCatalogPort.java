package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerServiceInfo;
import com.paylink.paylink.payment.port.InvalidBillerInputException;
import com.paylink.paylink.payment.port.UnknownBillerServiceException;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * In-memory catalog for the demo. It validates the required input field
 * before any biller is called, so an invalid request never reaches a biller.
 * Nada's catalog will replace this bean.
 */
public class SimulatedBillerCatalogPort implements BillerCatalogPort {

    private record CatalogEntry(UUID serviceId, String requiredField) {
    }

    private static final Map<BillerKey, CatalogEntry> SERVICES = Map.of(
            new BillerKey("ELECTRO", "ELECTRICITY"),
            new CatalogEntry(
                    UUID.fromString(
                            "11111111-1111-1111-1111-111111111111"),
                    "meterNumber"
            ),
            new BillerKey("AQUA", "WATER"),
            new CatalogEntry(
                    UUID.fromString(
                            "22222222-2222-2222-2222-222222222222"),
                    "customerNumber"
            ),
            new BillerKey("TOPUPNET", "MOBILE"),
            new CatalogEntry(
                    UUID.fromString(
                            "33333333-3333-3333-3333-333333333333"),
                    "mobileNumber"
            ),
            new BillerKey("NETCO", "INTERNET"),
            new CatalogEntry(
                    UUID.fromString(
                            "44444444-4444-4444-4444-444444444444"),
                    "customerNumber"
            )
    );

    @Override
    public BillerServiceInfo resolveService(
            BillerKey biller,
            Map<String, String> inputFields
    ) {
        Objects.requireNonNull(biller, "biller");
        Objects.requireNonNull(inputFields, "inputFields");

        CatalogEntry entry = SERVICES.get(biller);

        if (entry == null) {
            throw new UnknownBillerServiceException(
                    "Unknown biller service: " + biller.billerCode()
                            + "/" + biller.serviceCode()
            );
        }

        String value = inputFields.get(entry.requiredField());

        if (value == null || value.isBlank()) {
            throw new InvalidBillerInputException(
                    entry.requiredField() + " is required"
            );
        }

        return new BillerServiceInfo(entry.serviceId(), biller);
    }
}
