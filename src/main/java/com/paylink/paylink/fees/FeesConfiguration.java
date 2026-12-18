package com.paylink.paylink.fees;

import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.settings.ConfigService;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Locale;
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
    static final String PROMOTION_BILLER = "fee.promotion.biller";
    static final String PROMOTION_START = "fee.promotion.start";
    static final String PROMOTION_END = "fee.promotion.end";

    @Bean
    public FeePort feePort(ConfigService config, Clock clock) {
        FeeStrategy fixed = new FixedFeeStrategy(
                config.getDecimal(FIXED_AMOUNT, new BigDecimal("2.50")));
        FeeStrategy mobile = new PercentageFeeStrategy(
                config.getDecimal(PERCENTAGE_RATE, new BigDecimal("0.015")),
                config.getDecimal(PERCENTAGE_MIN, new BigDecimal("1.00")));
        FeeStrategy internet = new TieredFeeStrategy(
                config.getDecimal(TIERED_THRESHOLD, new BigDecimal("200")),
                config.getDecimal(TIERED_LOW, new BigDecimal("2.00")),
                config.getDecimal(TIERED_HIGH, new BigDecimal("4.00")));

        Map<String, FeeStrategy> strategies = new HashMap<>();
        for (String code : new String[] {"ELECTRO", "ELECTROCO", "AQUA", "AQUACO"}) {
            strategies.put(code, fixed);
        }
        strategies.put("TOPUPNET", mobile);
        for (String code : new String[] {"NETCO", "FIBERNET"}) {
            strategies.put(code, internet);
        }

        applyPromotion(strategies, config, clock);

        return new FeeService(strategies,
                config.getDecimal(COMMISSION_RATE, new BigDecimal("0.40")));
    }

    private void applyPromotion(Map<String, FeeStrategy> strategies, ConfigService config, Clock clock) {
        String biller = config.findString(PROMOTION_BILLER).orElse("").trim().toUpperCase(Locale.ROOT);
        if (biller.isEmpty()) {
            return;
        }
        FeeStrategy current = strategies.get(biller);
        if (current == null) {
            return;
        }
        LocalDate start = LocalDate.parse(config.getString(PROMOTION_START).trim());
        LocalDate end = LocalDate.parse(config.getString(PROMOTION_END).trim());
        strategies.put(biller, new PromotionFeeStrategy(current, start, end, clock));
    }
}