package com.paylink.paylink.payment.adapter.simulated;

import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerPort;
import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.payment.port.FraudPort;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Demo adapters that disappear as soon as the real module beans exist.
 * This keeps the payment flow runnable while Nada and Mahmoud are working.
 */
@Configuration
public class SimulatedAdaptersConfiguration {

    @Bean
    @ConditionalOnMissingBean(BillerCatalogPort.class)
    public BillerCatalogPort billerCatalogPort() {
        return new SimulatedBillerCatalogPort();
    }

    /**
     * The simulated biller is the default so tests and the demo never need
     * the mock servers. Setting {@code paylink.payment.biller=real} swaps it
     * for the bridge to Mahmoud's adult adapters.
     */
    @Bean
    @ConditionalOnMissingBean(BillerPort.class)
    @ConditionalOnProperty(
            prefix = "paylink.payment",
            name = "biller",
            havingValue = "simulated",
            matchIfMissing = true
    )
    public BillerPort billerPort(Clock clock) {
        return new SimulatedBillerPort(clock);
    }

    @Bean
    @ConditionalOnMissingBean(FeePort.class)
    public FeePort feePort() {
        return new SimulatedFeePort();
    }

    @Bean
    @ConditionalOnMissingBean(FraudPort.class)
    public FraudPort fraudPort() {
        return new SimulatedFraudPort();
    }
}
