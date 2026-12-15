package com.paylink.paylink.payment;

import com.paylink.paylink.biller.BillerAdapterRegistry;
import com.paylink.paylink.biller.BillerProperties;
import com.paylink.paylink.payment.adapter.PaymentBillerPortAdapter;
import com.paylink.paylink.payment.adapter.WalletServiceAdapter;
import com.paylink.paylink.payment.adapter.simulated.SimulatedAdaptersConfiguration;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.inquiry.BillInquiryService;
import com.paylink.paylink.payment.inquiry.BillInquiryServiceImpl;
import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerPort;
import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.payment.port.FraudPort;
import com.paylink.paylink.payment.port.WalletPort;
import com.paylink.paylink.wallet.WalletService;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/**
 * Wires the payment module. Simulated adapters keep the demo runnable until
 * Nada, Mahmoud and Hafsa provide the real implementations; each fallback
 * backs off as soon as a real bean of the same type exists.
 */
@Configuration
@EnableScheduling
@Import(SimulatedAdaptersConfiguration.class)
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

    /**
     * The bridge to Mahmoud's biller adapters. It is opt-in through
     * {@code paylink.payment.biller=real} so the deterministic demo and the
     * database-free tests keep working without the mock servers running.
     */
    @Bean
    @ConditionalOnMissingBean(BillerPort.class)
    @ConditionalOnProperty(
            prefix = "paylink.payment",
            name = "biller",
            havingValue = "real"
    )
    public BillerPort realBillerPort(BillerAdapterRegistry registry, ObjectProvider<BillerProperties> properties) {
        int capacity = properties.getIfAvailable() != null ? properties.getIfAvailable().effectiveMaxConcurrentCalls() : 250;
        return new PaymentBillerPortAdapter(registry, capacity);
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
            FeePort fee,
            FraudPort fraud,
            WalletPort wallet,
            BillerPort biller,
            PaymentRepository payments,
            PaymentStatusHistoryRepository history,
            BillerCallbackLogRepository callbackLogs,
            PaymentProperties properties,
            Clock clock,
            ApplicationEventPublisher events
    ) {
        return new PaymentServiceImpl(
                inquiries,
                catalog,
                fee,
                fraud,
                wallet,
                biller,
                payments,
                history,
                callbackLogs,
                properties,
                clock,
                events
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
            Clock clock,
            ApplicationEventPublisher events
    ) {
        return new PaymentRetryServiceImpl(
                payments,
                inquiries,
                biller,
                wallet,
                history,
                schedule,
                clock,
                events
        );
    }
}
