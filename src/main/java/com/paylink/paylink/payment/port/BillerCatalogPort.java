package com.paylink.paylink.payment.port;

import java.util.Map;

/**
 * Outbound port for the biller catalog owned by Nada. It validates the
 * customer input against the catalog and resolves the biller service id.
 */
public interface BillerCatalogPort {

    /** Validates the input fields and returns the matching catalog entry. */
    BillerServiceInfo resolveService(
            BillerKey biller,
            Map<String, String> inputFields
    );
}
