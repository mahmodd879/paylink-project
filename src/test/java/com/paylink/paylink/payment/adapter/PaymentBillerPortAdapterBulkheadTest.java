package com.paylink.paylink.payment.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.paylink.paylink.biller.BillerAdapter;
import com.paylink.paylink.biller.BillerAdapterRegistry;
import com.paylink.paylink.biller.BillerCode;
import com.paylink.paylink.biller.BillerPaymentRequest;
import com.paylink.paylink.biller.BillerPaymentResult;
import com.paylink.paylink.biller.BillInquiryResult;
import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillPaymentCommand;
import com.paylink.paylink.payment.port.BillPaymentStatus;
import com.paylink.paylink.payment.port.BillStatusQuery;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerTimeoutException;
import com.paylink.paylink.payment.port.BillerUnavailableException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;

class PaymentBillerPortAdapterBulkheadTest {

    @Test
    void shouldIsolateSlowBillerWithoutBlockingHealthyBillers() throws Exception {
        CountDownLatch aquaEntered = new CountDownLatch(1);
        CountDownLatch releaseAqua = new CountDownLatch(1);

        BillerAdapter slowAquaAdapter = new BillerAdapter() {
            @Override
            public BillerCode supportedBiller() {
                return BillerCode.AQUACO;
            }

            @Override
            public BillInquiryResult inquire(String subscriberAccount) {
                return new BillInquiryResult(
                        BillerCode.AQUACO,
                        subscriberAccount,
                        "Sara",
                        new BigDecimal("220.00"),
                        true
                );
            }

            @Override
            public BillerPaymentResult pay(BillerPaymentRequest request) {
                aquaEntered.countDown();
                try {
                    releaseAqua.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
                return BillerPaymentResult.succeeded("AQC-1");
            }

            @Override
            public BillerPaymentResult queryStatus(String paymentReference) {
                return BillerPaymentResult.succeeded("AQC-1");
            }
        };

        BillerAdapter fastElectroAdapter = new BillerAdapter() {
            @Override
            public BillerCode supportedBiller() {
                return BillerCode.ELECTROCO;
            }

            @Override
            public BillInquiryResult inquire(String subscriberAccount) {
                return new BillInquiryResult(
                        BillerCode.ELECTROCO,
                        subscriberAccount,
                        "Ahmed",
                        new BigDecimal("350.00"),
                        true
                );
            }

            @Override
            public BillerPaymentResult pay(BillerPaymentRequest request) {
                return BillerPaymentResult.succeeded("ELC-1");
            }

            @Override
            public BillerPaymentResult queryStatus(String paymentReference) {
                return BillerPaymentResult.succeeded("ELC-1");
            }
        };

        BillerAdapterRegistry registry = new BillerAdapterRegistry(
                List.of(slowAquaAdapter, fastElectroAdapter)
        );
        PaymentBillerPortAdapter port =
                new PaymentBillerPortAdapter(registry, 1);

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> firstAquaCall = executor.submit(() -> port.pay(
                    new BillPaymentCommand(
                            "WTR-1",
                            new BillerKey("AQUA", "WATER"),
                            new BigDecimal("220.00"),
                            "PAY-1"
                    )
            ));

            aquaEntered.await(2, TimeUnit.SECONDS);

            assertThrows(BillerUnavailableException.class, () -> port.pay(
                    new BillPaymentCommand(
                            "WTR-2",
                            new BillerKey("AQUA", "WATER"),
                            new BigDecimal("220.00"),
                            "PAY-2"
                    )
            ));

            var electroResult = port.inquire(
                    new BillInquiryCommand(
                            new BillerKey("ELECTRO", "ELECTRICITY"),
                            Map.of("meterNumber", "MTR-100")
                    )
            );
            assertEquals("Ahmed", electroResult.customerName());

            assertEquals(
                    BillPaymentStatus.UNKNOWN,
                    port.queryStatus(new BillStatusQuery("AQUA", "PAY-2"))
            );

            releaseAqua.countDown();
            firstAquaCall.get(2, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void shouldReleasePermitWhenAdapterThrowsTimeoutException() {
        AtomicBoolean shouldFail = new AtomicBoolean(true);

        BillerAdapter flakyElectroAdapter = new BillerAdapter() {
            @Override
            public BillerCode supportedBiller() {
                return BillerCode.ELECTROCO;
            }

            @Override
            public BillInquiryResult inquire(String subscriberAccount) {
                return new BillInquiryResult(
                        BillerCode.ELECTROCO,
                        subscriberAccount,
                        "Ahmed",
                        new BigDecimal("350.00"),
                        true
                );
            }

            @Override
            public BillerPaymentResult pay(BillerPaymentRequest request) {
                if (shouldFail.get()) {
                    throw new ResourceAccessException("Read timed out");
                }
                return BillerPaymentResult.succeeded("ELC-OK");
            }

            @Override
            public BillerPaymentResult queryStatus(String paymentReference) {
                return BillerPaymentResult.succeeded("ELC-OK");
            }
        };

        BillerAdapterRegistry registry =
                new BillerAdapterRegistry(List.of(flakyElectroAdapter));
        PaymentBillerPortAdapter port =
                new PaymentBillerPortAdapter(registry, 1);

        assertThrows(BillerTimeoutException.class, () -> port.pay(
                new BillPaymentCommand(
                        "ELC-1",
                        new BillerKey("ELECTRO", "ELECTRICITY"),
                        new BigDecimal("350.00"),
                        "PAY-1"
                )
        ));

        shouldFail.set(false);
        var secondResult = port.pay(
                new BillPaymentCommand(
                        "ELC-2",
                        new BillerKey("ELECTRO", "ELECTRICITY"),
                        new BigDecimal("350.00"),
                        "PAY-2"
                )
        );
        assertEquals(BillPaymentStatus.SUCCESS, secondResult.status());
    }

    @Test
    void shouldRejectNonPositiveBulkheadCapacity() {
        BillerAdapterRegistry registry = new BillerAdapterRegistry(List.of());
        assertThrows(
                IllegalArgumentException.class,
                () -> new PaymentBillerPortAdapter(registry, 0)
        );
    }
}
