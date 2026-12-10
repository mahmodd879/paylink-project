package com.paylink.paylink.payment.inquiry;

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

    static final Duration INQUIRY_VALIDITY = Duration.ofMinutes(5);

    private final BillerCatalogPort catalog;
    private final BillerPort billerPort;
    private final FeePort feePort;
    private final BillInquiryRepository repository;
    private final Clock clock;

    public BillInquiryServiceImpl(
            BillerCatalogPort catalog,
            BillerPort billerPort,
            FeePort feePort,
            BillInquiryRepository repository
    ) {
        this(catalog, billerPort, feePort, repository,
                Clock.systemDefaultZone());
    }

    BillInquiryServiceImpl(
            BillerCatalogPort catalog,
            BillerPort billerPort,
            FeePort feePort,
            BillInquiryRepository repository,
            Clock clock
    ) {
        this.catalog = catalog;
        this.billerPort = billerPort;
        this.feePort = feePort;
        this.repository = repository;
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
        LocalDateTime expiresAt = createdAt.plus(INQUIRY_VALIDITY);

        BillInquiry inquiry = new BillInquiry(
                UUID.randomUUID(),
                request.customerId(),
                service.serviceId(),
                request.inputFields(),
                new BillAmounts(
                        bill.billAmount(),
                        fee.fee(),
                        fee.total()
                ),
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
