package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentResult;
import com.paylink.paylink.payment.port.BillPaymentStatus;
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

        String reference = "SIM-" + command.biller().serviceCode()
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
        return new BillPaymentResult(
                command.providerReference(),
                BillPaymentStatus.SUCCESS,
                "Payment accepted"
        );
    }

    @Override
    public BillPaymentStatus queryStatus(String providerReference) {
        return BillPaymentStatus.SUCCESS;
    }
}
