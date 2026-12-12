package com.paylink.paylink.payment;

import com.paylink.paylink.payment.adapter.WalletServiceAdapter;
import com.paylink.paylink.payment.adapter.simulated.SimulatedBillerCatalogPort;
import com.paylink.paylink.payment.adapter.simulated.SimulatedBillerPort;
import com.paylink.paylink.payment.adapter.simulated.SimulatedFeePort;
import com.paylink.paylink.payment.adapter.simulated.SimulatedFraudPort;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.inquiry.BillInquiryService;
import com.paylink.paylink.payment.inquiry.BillInquiryServiceImpl;
import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerPort;
import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.payment.port.FraudPort;
import com.paylink.paylink.payment.port.WalletPort;
import com.paylink.paylink.wallet.WalletService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/**
 * Wires the payment module. Simulated adapters keep the demo runnable until
 * Nada, Mahmoud and Hafsa provide the real implementations; each fallback
 * backs off as soon as a real bean of the same type exists.
 */
@Configuration
@EnableScheduling
public class PaymentConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock paymentClock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    @ConditionalOnMissingBean(WalletPort.class)
    public WalletPort walletPort(WalletService walletService) {
        return new WalletServiceAdapter(walletService);
    }

    @Bean
    @ConditionalOnMissingBean(BillerCatalogPort.class)
    public BillerCatalogPort billerCatalogPort() {
        return new SimulatedBillerCatalogPort();
    }

    @Bean
    @ConditionalOnMissingBean(BillerPort.class)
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

    @Bean
    public RetrySchedule retrySchedule(PaymentProperties properties) {
        return properties.retrySchedule();
    }

    @Bean
    public BillInquiryService billInquiryService(
            BillerCatalogPort catalog,
            BillerPort biller,
            FeePort fee,
            BillInquiryRepository inquiries,
            PaymentProperties properties,
            Clock clock
    ) {
        return new BillInquiryServiceImpl(
                catalog,
                biller,
                fee,
                inquiries,
                properties,
                clock
        );
    }

    @Bean
    public PaymentService paymentService(
            BillInquiryRepository inquiries,
            BillerCatalogPort catalog,
            FraudPort fraud,
            WalletPort wallet,
            BillerPort biller,
            PaymentRepository payments,
            PaymentStatusHistoryRepository history,
            Clock clock
    ) {
        return new PaymentServiceImpl(
                inquiries,
                catalog,
                fraud,
                wallet,
                biller,
                payments,
                history,
                clock
        );
    }

    @Bean
    public PaymentQueryService paymentQueryService(
            PaymentRepository payments,
            PaymentStatusHistoryRepository history
    ) {
        return new PaymentQueryServiceImpl(payments, history);
    }

    @Bean
    public PaymentRetryService paymentRetryService(
            PaymentRepository payments,
            BillInquiryRepository inquiries,
            BillerPort biller,
            WalletPort wallet,
            PaymentStatusHistoryRepository history,
            RetrySchedule schedule,
            Clock clock
    ) {
        return new PaymentRetryServiceImpl(
                payments,
                inquiries,
                biller,
                wallet,
                history,
                schedule,
                clock
        );
    }
}
