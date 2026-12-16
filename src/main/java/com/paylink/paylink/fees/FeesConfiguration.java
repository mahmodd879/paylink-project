package com.paylink.paylink.fees;

import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.settings.ConfigService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration
public class FeesConfiguration {

    static final String FIXED_AMOUNT = "fee.fixed.amount";
    static final String PERCENTAGE_RATE = "fee.percentage.rate";
    static final String PERCENTAGE_MIN = "fee.percentage.min";
    static final String TIERED_THRESHOLD = "fee.tiered.threshold";
    static final String TIERED_LOW = "fee.tiered.low";
    static final String TIERED_HIGH = "fee.tiered.high";
    static final String COMMISSION_RATE = "fee.commission.rate";

    @Bean
    public FeePort feePort(ConfigService config) {
        FeeStrategy fixed = new FixedFeeStrategy(config.getDecimal(FIXED_AMOUNT));
        FeeStrategy mobile = new PercentageFeeStrategy(
                config.getDecimal(PERCENTAGE_RATE),
                config.getDecimal(PERCENTAGE_MIN));
        FeeStrategy internet = new TieredFeeStrategy(
                config.getDecimal(TIERED_THRESHOLD),
                config.getDecimal(TIERED_LOW),
                config.getDecimal(TIERED_HIGH));

        return new FeeService(
                Map.of(
                        "ELECTROCO", fixed,
                        "AQUACO", fixed,
                        "TOPUPNET", mobile,
                        "NETCO", internet,
                        "FIBERNET", internet),
                config.getDecimal(COMMISSION_RATE));
    }
}