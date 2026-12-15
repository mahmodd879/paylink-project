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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

public class PaymentBillerPortAdapter implements BillerPort {

    private static final int DEFAULT_MAX_CONCURRENT_CALLS = 10;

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
    private final Map<BillerCode, Semaphore> bulkheads;

    public PaymentBillerPortAdapter(BillerAdapterRegistry registry) {
        this(registry, DEFAULT_MAX_CONCURRENT_CALLS);
    }

    public PaymentBillerPortAdapter(
            BillerAdapterRegistry registry,
            int maxConcurrentCallsPerBiller
    ) {
        this.registry = Objects.requireNonNull(registry, "registry");
        if (maxConcurrentCallsPerBiller <= 0) {
            throw new IllegalArgumentException(
                    "maxConcurrentCallsPerBiller must be positive"
            );
        }
        Map<BillerCode, Semaphore> semaphores =
                new EnumMap<>(BillerCode.class);
        for (BillerCode code : BillerCode.values()) {
            semaphores.put(
                    code,
                    new Semaphore(maxConcurrentCallsPerBiller, true)
            );
        }
        this.bulkheads = Map.copyOf(semaphores);
    }

    @Override
    public BillInquiryResult inquire(BillInquiryCommand command) {
        Objects.requireNonNull(command, "command");

        BillerCode code = billerCode(command.biller());
        String account = subscriberAccount(code, command.inputFields());

        com.paylink.paylink.biller.BillInquiryResult bill =
                executeWithBulkhead(code, () -> {
                    try {
                        return registry.getAdapter(code).inquire(account);
                    } catch (ResourceAccessException exception) {
                        throw new BillerUnavailableException(
                                "Biller " + code + " is not reachable"
                        );
                    }
                });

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

        BillerPaymentResult result = executeWithBulkhead(code, () -> {
            try {
                return adapter.pay(new BillerPaymentRequest(
                        command.paymentReference(),
                        command.providerReference(),
                        command.amount()
                ));
            } catch (ResourceAccessException exception) {
                throw new BillerTimeoutException(
                        "Biller " + code + " did not answer"
                );
            }
        });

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
            return executeWithBulkhead(code, () -> {
                BillerPaymentResult result = registry.getAdapter(code)
                        .queryStatus(query.paymentReference());

                return switch (result.status()) {
                    case SUCCEEDED -> BillPaymentStatus.SUCCESS;
                    case PENDING, TIMEOUT -> BillPaymentStatus.UNKNOWN;
                    case FAILED -> BillPaymentStatus.REFUSED;
                };
            });
        } catch (ResourceAccessException | BillerUnavailableException exception) {
            return BillPaymentStatus.UNKNOWN;
        }
    }

    private <T> T executeWithBulkhead(BillerCode code, Supplier<T> action) {
        Semaphore semaphore = bulkheads.get(code);
        if (!semaphore.tryAcquire()) {
            throw new BillerUnavailableException(
                    "Biller " + code + " bulkhead capacity exceeded"
            );
        }
        try {
            return action.get();
        } finally {
            semaphore.release();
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
