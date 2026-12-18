package com.paylink.paylink.biller.catalog;

import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerServiceInfo;
import com.paylink.paylink.payment.port.InvalidBillerInputException;
import com.paylink.paylink.payment.port.UnknownBillerServiceException;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class JpaBillerCatalogAdapter implements BillerCatalogPort {
    private final BillerRepository billerRepository;
    private final BillerServiceRepository serviceRepository;
    private final BillerInputFieldRepository inputFieldRepository;

    public JpaBillerCatalogAdapter(
            BillerRepository billerRepository,
            BillerServiceRepository serviceRepository,
            BillerInputFieldRepository inputFieldRepository
    ) {
        this.billerRepository =
                Objects.requireNonNull(billerRepository, "billerRepository");
        this.serviceRepository =
                Objects.requireNonNull(serviceRepository, "serviceRepository");
        this.inputFieldRepository = Objects.requireNonNull(
                inputFieldRepository,
                "inputFieldRepository"
        );
    }

    @Override
    public BillerServiceInfo resolveService(
            BillerKey biller,
            Map<String, String> inputFields
    ) {
        Objects.requireNonNull(biller, "biller");

        if (inputFields == null) {
            throw new InvalidBillerInputException(
                    "Input fields are required"
            );
        }

        Biller activeBiller = billerRepository
                .findByCode(biller.billerCode())
                .filter(candidate ->
                        candidate.getStatus() == Biller.Status.ACTIVE
                )
                .orElseThrow(() -> unknownService(biller));

        BillerService activeService = serviceRepository
                .findByBiller_IdAndCode(
                        activeBiller.getId(),
                        biller.serviceCode()
                )
                .filter(BillerService::isActive)
                .orElseThrow(() -> unknownService(biller));

        for (BillerInputField field
                : inputFieldRepository
                        .findByService_IdOrderByFieldNameAsc(
                                activeService.getId()
                        )) {
            String value = inputFields.get(field.getFieldName());

            if (value == null || value.isBlank()) {
                if (field.isRequired()) {
                    throw new InvalidBillerInputException(
                            field.getFieldName() + " is required"
                    );
                }
                continue;
            }

            String regex = field.getValidationRegex();
            if (regex != null
                    && !Pattern.compile(regex).matcher(value).matches()) {
                throw new InvalidBillerInputException(
                        field.getFieldName() + " has an invalid format"
                );
            }
        }

        return new BillerServiceInfo(activeService.getId(), biller);
    }

    private static UnknownBillerServiceException unknownService(
            BillerKey biller
    ) {
        return new UnknownBillerServiceException(
                "Unknown or inactive biller service: "
                        + biller.billerCode()
                        + "/"
                        + biller.serviceCode()
        );
    }
}