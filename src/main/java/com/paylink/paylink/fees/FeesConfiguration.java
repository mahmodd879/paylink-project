package com.paylink.paylink.fees;

import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.settings.ConfigService;

import java.util.Map;

public class FeesConfiguration {

    public FeePort feePort(ConfigService config) {
        FeeStrategy fixed = new FixedFeeStrategy(config.getDecimal("fee.fixed.amount"));
        FeeStrategy mobile = new PercentageFeeStrategy(
                config.getDecimal("fee.percentage.rate"),
                config.getDecimal("fee.percentage.min"));
        FeeStrategy internet = new TieredFeeStrategy(
                config.getDecimal("fee.tiered.threshold"),
                config.getDecimal("fee.tiered.low"),
                config.getDecimal("fee.tiered.high"));

        return new FeeService(
                Map.of(
                        "ELECTROCO", fixed,
                        "AQUACO", fixed,
                        "TOPUPNET", mobile,
                        "NETCO", internet,
                        "FIBERNET", internet),
                config.getDecimal("fee.commission.rate"));
    }
}