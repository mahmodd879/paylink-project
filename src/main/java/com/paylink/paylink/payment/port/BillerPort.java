package com.paylink.paylink.payment.port;

/**
 * Outbound port for biller integration owned by Mahmoud. Adapters hide the
 * protocol of each biller (REST, SOAP or async callback) behind this contract.
 */
public interface BillerPort {

    /** Inquires about the customer's bill (FR-8). */
    BillInquiryResult inquire(BillInquiryCommand command);

    /** Sends a payment instruction to the biller (FR-9). */
    BillPaymentResult pay(BillPaymentCommand command);

    /** Queries the final status of a payment, used by timeout retries. */
    BillPaymentStatus queryStatus(String providerReference);
}
