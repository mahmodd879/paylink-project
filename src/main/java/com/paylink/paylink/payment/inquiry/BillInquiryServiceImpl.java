package com.paylink.paylink.payment.inquiry;

import com.paylink.paylink.payment.PaymentProperties;
import com.paylink.paylink.payment.port.BillInquiryCommand;
import com.paylink.paylink.payment.port.BillInquiryResult;
import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerPort;
import com.paylink.paylink.payment.port.BillerServiceInfo;
import com.paylink.paylink.payment.port.FeeBreakdown;
import com.paylink.paylink.payment.port.FeePort;

import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Creates a bill inquiry (FR-8). It reads the catalog, asks the biller and
 * calculates the fee, but it never touches the wallet: no money moves.
 */
public class BillInquiryServiceImpl implements BillInquiryService {

    private final BillerCatalogPort catalog;
    private final BillerPort billerPort;
    private final FeePort feePort;
    private final BillInquiryRepository repository;
    private final Duration inquiryValidity;
    private final Clock clock;

    public BillInquiryServiceImpl(
            BillerCatalogPort catalog,
            BillerPort billerPort,
            FeePort feePort,
            BillInquiryRepository repository,
            PaymentProperties properties
    ) {
        this(catalog, billerPort, feePort, repository,
                properties.getInquiryValidity(), Clock.systemDefaultZone());
    }

    public BillInquiryServiceImpl(
            BillerCatalogPort catalog,
            BillerPort billerPort,
            FeePort feePort,
            BillInquiryRepository repository,
            PaymentProperties properties,
            Clock clock
    ) {
        this(catalog, billerPort, feePort, repository,
                properties.getInquiryValidity(), clock);
    }

    BillInquiryServiceImpl(
            BillerCatalogPort catalog,
            BillerPort billerPort,
            FeePort feePort,
            BillInquiryRepository repository,
            Duration inquiryValidity,
            Clock clock
    ) {
        this.catalog = catalog;
        this.billerPort = billerPort;
        this.feePort = feePort;
        this.repository = repository;
        this.inquiryValidity = inquiryValidity;
        this.clock = clock;
    }

    @Override
    @Transactional
    public BillInquiryView inquire(BillInquiryRequest request) {
        BillerServiceInfo service = catalog.resolveService(
                request.biller(),
                request.inputFields()
        );

        BillInquiryResult bill = billerPort.inquire(new BillInquiryCommand(
                request.biller(),
                request.inputFields()
        ));

        if (!bill.payable()) {
            throw new NoOutstandingBillException(
                    "No outstanding bill for " + request.biller()
            );
        }

        FeeBreakdown fee = feePort.calculateFee(
                request.biller(),
                bill.billAmount()
        );

        LocalDateTime createdAt = LocalDateTime.now(clock);
        LocalDateTime expiresAt = createdAt.plus(inquiryValidity);

        BillInquiry inquiry = new BillInquiry(
                UUID.randomUUID(),
                request.customerId(),
                service.serviceId(),
                request.biller().billerCode(),
                request.inputFields(),
                new BillAmounts(
                        bill.billAmount(),
                        fee.fee(),
                        fee.total()
                ),
                bill.providerReference(),
                createdAt,
                expiresAt
        );

        repository.save(inquiry);

        return new BillInquiryView(
                inquiry.getInquiryId(),
                request.biller(),
                inquiry.getBillAmount(),
                inquiry.getServiceFee(),
                inquiry.getTotalAmount(),
                inquiry.getExpiresAt()
        );
    }
}
