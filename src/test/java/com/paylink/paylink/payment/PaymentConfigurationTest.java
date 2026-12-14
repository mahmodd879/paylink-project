package com.paylink.paylink.payment;

import com.paylink.paylink.biller.BillerAdapterRegistry;
import com.paylink.paylink.payment.adapter.PaymentBillerPortAdapter;
import com.paylink.paylink.payment.adapter.simulated.SimulatedBillerPort;
import com.paylink.paylink.payment.inquiry.BillInquiryRepository;
import com.paylink.paylink.payment.inquiry.BillInquiryService;
import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerPort;
import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.payment.port.FraudPort;
import com.paylink.paylink.payment.port.WalletPort;
import com.paylink.paylink.wallet.WalletService;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** The wiring must create every payment bean without real adapters. */
class PaymentConfigurationTest {

    private final FeePort customFeePort = mock(FeePort.class);

    private ApplicationContextRunner runner() {
        return new ApplicationContextRunner()
                .withUserConfiguration(PaymentConfiguration.class)
                .withBean(WalletService.class,
                        () -> mock(WalletService.class))
                .withBean(BillInquiryRepository.class,
                        () -> mock(BillInquiryRepository.class))
                .withBean(PaymentRepository.class,
                        () -> mock(PaymentRepository.class))
                .withBean(PaymentStatusHistoryRepository.class,
                        () -> mock(PaymentStatusHistoryRepository.class))
                .withBean(BillerCallbackLogRepository.class,
                        () -> mock(BillerCallbackLogRepository.class))
                .withBean(PaymentProperties.class,
                        PaymentProperties::new);
    }

    @Test
    void contextCreatesEveryPaymentBean() {

        runner().run(context -> {
            assertNull(context.getStartupFailure(),
                    () -> "Context failed: "
                            + context.getStartupFailure());

            assertNotNull(context.getBean(BillInquiryService.class));
            assertNotNull(context.getBean(PaymentService.class));
            assertNotNull(context.getBean(PaymentQueryService.class));
            assertNotNull(context.getBean(PaymentRetryService.class));

            assertNotNull(context.getBean(WalletPort.class));
            assertNotNull(context.getBean(BillerCatalogPort.class));
            assertNotNull(context.getBean(BillerPort.class));
            assertNotNull(context.getBean(FeePort.class));
            assertNotNull(context.getBean(FraudPort.class));
            assertNotNull(context.getBean(RetrySchedule.class));
        });
    }

    @Test
    void aProvidedFeePortReplacesTheSimulatedOne() {

        runner()
                .withBean(FeePort.class, () -> customFeePort)
                .run(context -> {
                    assertNull(context.getStartupFailure(),
                            () -> "Context failed: "
                                    + context.getStartupFailure());

                    assertSame(customFeePort,
                            context.getBean(FeePort.class));
                });
    }

    @Test
    void simulatedAdaptersProduceAPayableBill() {

        runner().run(context -> {
            BillerCatalogPort catalog =
                    context.getBean(BillerCatalogPort.class);
            BillerPort biller = context.getBean(BillerPort.class);
            BillerKey key = new BillerKey("ELECTRO", "ELECTRICITY");
            Map<String, String> input = Map.of("meterNumber", "M-1");

            var info = catalog.resolveService(key, input);
            var result = biller.inquire(
                    new BillInquiryCommand(info.biller(), input));

            assertTrue(result.payable());
        });
    }

    @Test
    void theDefaultModeStaysSimulated_evenWhenTheRealRegistryExists() {

        runner()
                .withBean(BillerAdapterRegistry.class,
                        () -> new BillerAdapterRegistry(List.of()))
                .run(context -> {
                    assertNull(context.getStartupFailure(),
                            () -> "Context failed: "
                                    + context.getStartupFailure());

                    assertInstanceOf(SimulatedBillerPort.class,
                            context.getBean(BillerPort.class));
                });
    }

    @Test
    void realModeWiresTheBridgeToTheBillerModule() {

        runner()
                .withPropertyValues("paylink.payment.biller=real")
                .withBean(BillerAdapterRegistry.class,
                        () -> new BillerAdapterRegistry(List.of()))
                .run(context -> {
                    assertNull(context.getStartupFailure(),
                            () -> "Context failed: "
                                    + context.getStartupFailure());

                    assertEquals(PaymentBillerPortAdapter.class,
                            context.getBean(BillerPort.class).getClass());
                });
    }
}
