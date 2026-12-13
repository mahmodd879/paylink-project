package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillStatusQuery;
import com.paylink.paylink.payment.port.BillerPort;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

/**
 * A deterministic in-process biller for the demo. The same input always
 * produces the same bill and provider reference, so a retry can safely ask
 * for the status again. Mahmoud's real adapters will replace this bean.
 */
public class SimulatedBillerPort implements BillerPort {

    private static final int MIN_BILL = 100;
    private static final int BILL_RANGE = 400;
    private static final String DEMO_FIELD = "demo";
    private static final String REFUSE_MODE = "REFUSE";
    private static final String UNKNOWN_MODE = "UNKNOWN";
    private static final String NORMAL_PREFIX = "SIM-";
    private static final String REFUSE_PREFIX = "SIM-REFUSE-";
    private static final String UNKNOWN_PREFIX = "SIM-UNKNOWN-";

    private final Clock clock;

    public SimulatedBillerPort() {
        this(Clock.systemDefaultZone());
    }

    public SimulatedBillerPort(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public BillInquiryResult inquire(BillInquiryCommand command) {
        int seed = 31 * command.biller().hashCode()
                + command.inputFields().hashCode();
        int bucket = Math.floorMod(seed, BILL_RANGE);

        BigDecimal amount = BigDecimal.valueOf(MIN_BILL + bucket)
                .setScale(2, RoundingMode.HALF_UP);

        String reference = prefixFor(command) + command.biller().serviceCode()
                + "-" + Integer.toHexString(seed & 0x7fffffff)
                .toUpperCase(Locale.ROOT);

        return new BillInquiryResult(
                reference,
                command.biller(),
                amount,
                "Demo Customer",
                LocalDateTime.now(clock).plusDays(7)
        );
    }

    @Override
    public BillPaymentResult pay(BillPaymentCommand command) {
        String reference = command.providerReference();

        if (reference.startsWith(REFUSE_PREFIX)) {
            return new BillPaymentResult(
                    reference,
                    BillPaymentStatus.REFUSED,
                    "Biller refused the payment (demo)"
            );
        }

        if (reference.startsWith(UNKNOWN_PREFIX)) {
            return new BillPaymentResult(
                    reference,
                    BillPaymentStatus.UNKNOWN,
                    "Biller did not answer (demo)"
            );
        }

        return new BillPaymentResult(
                reference,
                BillPaymentStatus.SUCCESS,
                "Payment accepted"
        );
    }

    /**
     * A refusal is already decided in {@link #pay}; the only payments that
     * reach this method are {@code UNKNOWN} ones, and the demo always
     * confirms them on the next check.
     */
    @Override
    public BillPaymentStatus queryStatus(BillStatusQuery query) {
        return BillPaymentStatus.SUCCESS;
    }

    /**
     * Demo mode: an inquiry that sends {@code "demo": "REFUSE"} produces a
     * reference the simulated biller refuses, and {@code "demo": "UNKNOWN"}
     * one it cannot confirm on the first attempt. Any other input keeps the
     * normal happy path.
     */
    private String prefixFor(BillInquiryCommand command) {
        String mode = command.inputFields()
                .getOrDefault(DEMO_FIELD, "")
                .toUpperCase(Locale.ROOT);

        return switch (mode) {
            case REFUSE_MODE -> REFUSE_PREFIX;
            case UNKNOWN_MODE -> UNKNOWN_PREFIX;
            default -> NORMAL_PREFIX;
        };
    }
}
