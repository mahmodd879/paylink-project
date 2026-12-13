package com.paylink.paylink.payment.adapter;

import com.paylink.paylink.biller.BillerAdapter;
import com.paylink.paylink.biller.BillerAdapterRegistry;
import com.paylink.paylink.biller.BillerCode;
import com.paylink.paylink.biller.BillerPaymentRequest;
import com.paylink.paylink.biller.BillerPaymentResult;
import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillStatusQuery;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerPort;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.BillerUnavailableException;
import com.paylink.paylink.payment.port.InvalidBillerInputException;
import com.paylink.paylink.payment.port.UnknownBillerServiceException;

import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Adapter between the payment module and the biller module (Adapter and
 * Ports &amp; Adapters patterns). The bridge lives in the payment module on
 * purpose: Mahmoud's adapters stay untouched, and the translation between
 * biller keys, subscriber accounts and outcome names exists in one place.
 *
 * <p>Money-safety rules encoded here:</p>
 * <ul>
 *     <li>{@code TIMEOUT} and network failures on a debit become
 *     {@link BillerTimeoutException}, so the payment stays {@code UNKNOWN}
 *     and the hold stays reserved.</li>
 *     <li>A status check that times out stays {@code UNKNOWN}; it never
 *     invents a refusal.</li>
 *     <li>A failed inquiry is a 503, not a rejected payment.</li>
 * </ul>
 */
public class PaymentBillerPortAdapter implements BillerPort {

    private static final Map<String, BillerCode> BILLER_CODES = Map.of(
            "ELECTRO", BillerCode.ELECTROCO,
            "AQUA", BillerCode.AQUACO,
            "TOPUPNET", BillerCode.TOPUPNET
    );

    private static final Map<BillerCode, String> ACCOUNT_FIELDS = Map.of(
            BillerCode.ELECTROCO, "meterNumber",
            BillerCode.AQUACO, "customerNumber",
            BillerCode.TOPUPNET, "mobileNumber"
    );

    private static final List<String> KNOWN_ACCOUNT_FIELDS = List.of(
            "meterNumber",
            "customerNumber",
            "mobileNumber"
    );

    private static final String DEFAULT_REFUSAL =
            "Biller refused the payment";

    private final BillerAdapterRegistry registry;

    public PaymentBillerPortAdapter(BillerAdapterRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    @Override
    public BillInquiryResult inquire(BillInquiryCommand command) {
        Objects.requireNonNull(command, "command");

        BillerCode code = billerCode(command.biller());
        String account = subscriberAccount(code, command.inputFields());

        com.paylink.paylink.biller.BillInquiryResult bill;
        try {
            bill = registry.getAdapter(code).inquire(account);
        } catch (ResourceAccessException exception) {
            throw new BillerUnavailableException(
                    "Biller " + code + " is not reachable"
            );
        }

        return new BillInquiryResult(
                account,
                command.biller(),
                amountDue(bill),
                bill.subscriberName(),
                null
        );
    }

    @Override
    public BillPaymentResult pay(BillPaymentCommand command) {
        Objects.requireNonNull(command, "command");

        BillerCode code = billerCode(command.biller());
        BillerAdapter adapter = registry.getAdapter(code);

        BillerPaymentResult result;
        try {
            result = adapter.pay(new BillerPaymentRequest(
                    command.paymentReference(),
                    command.providerReference(),
                    command.amount()
            ));
        } catch (ResourceAccessException exception) {
            throw new BillerTimeoutException(
                    "Biller " + code + " did not answer"
            );
        }

        return switch (result.status()) {
            case SUCCEEDED -> new BillPaymentResult(
                    reference(result, command),
                    BillPaymentStatus.SUCCESS,
                    null
            );
            case PENDING -> new BillPaymentResult(
                    reference(result, command),
                    BillPaymentStatus.UNKNOWN,
                    result.errorMessage()
            );
            case FAILED -> new BillPaymentResult(
                    command.paymentReference(),
                    BillPaymentStatus.REFUSED,
                    refusalMessage(result)
            );
            case TIMEOUT -> throw new BillerTimeoutException(
                    "Biller " + code + " did not answer in time"
            );
        };
    }

    @Override
    public BillPaymentStatus queryStatus(BillStatusQuery query) {
        Objects.requireNonNull(query, "query");

        BillerCode code = billerCode(query.billerCode());

        try {
            BillerPaymentResult result = registry.getAdapter(code)
                    .queryStatus(query.paymentReference());

            return switch (result.status()) {
                case SUCCEEDED -> BillPaymentStatus.SUCCESS;
                case PENDING, TIMEOUT -> BillPaymentStatus.UNKNOWN;
                case FAILED -> BillPaymentStatus.REFUSED;
            };
        } catch (ResourceAccessException exception) {
            return BillPaymentStatus.UNKNOWN;
        }
    }

    private static BillerCode billerCode(BillerKey biller) {
        return billerCode(biller.billerCode());
    }

    private static BillerCode billerCode(String billerCode) {
        BillerCode code = BILLER_CODES.get(billerCode);

        if (code == null) {
            throw new UnknownBillerServiceException(
                    "No biller adapter for: " + billerCode
            );
        }

        return code;
    }

    private static String subscriberAccount(
            BillerCode code,
            Map<String, String> inputFields
    ) {
        String expected = ACCOUNT_FIELDS.get(code);
        String value = inputFields.get(expected);

        if (isBlank(value)) {
            value = KNOWN_ACCOUNT_FIELDS.stream()
                    .map(inputFields::get)
                    .filter(field -> !isBlank(field))
                    .findFirst()
                    .orElse(null);
        }

        if (isBlank(value)) {
            throw new InvalidBillerInputException(
                    expected + " is required"
            );
        }

        return value;
    }

    private static BigDecimal amountDue(
            com.paylink.paylink.biller.BillInquiryResult bill
    ) {
        if (!bill.due() || bill.amountDue() == null) {
            return BigDecimal.ZERO;
        }

        return bill.amountDue();
    }

    private static String reference(
            BillerPaymentResult result,
            BillPaymentCommand command
    ) {
        String transactionId = result.billerTransactionId();

        if (isBlank(transactionId)) {
            return command.paymentReference();
        }

        return transactionId;
    }

    private static String refusalMessage(BillerPaymentResult result) {
        if (!isBlank(result.errorMessage())) {
            return result.errorMessage();
        }

        if (!isBlank(result.errorCode())) {
            return result.errorCode();
        }

        return DEFAULT_REFUSAL;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
