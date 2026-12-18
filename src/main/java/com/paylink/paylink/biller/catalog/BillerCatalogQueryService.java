package com.paylink.paylink.biller.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BillerCatalogQueryService {
    private final BillerRepository billerRepository;
    private final BillerServiceRepository serviceRepository;
    private final BillerInputFieldRepository inputFieldRepository;

    public BillerCatalogQueryService(
            BillerRepository billerRepository,
            BillerServiceRepository serviceRepository,
            BillerInputFieldRepository inputFieldRepository
    ) {
        this.billerRepository = billerRepository;
        this.serviceRepository = serviceRepository;
        this.inputFieldRepository = inputFieldRepository;
    }

    public record InputFieldSummary(
            String fieldName,
            String label,
            String dataType,
            boolean required,
            String validationRegex
    ) {}

    public record ServiceSummary(
            UUID id,
            String code,
            String name,
            BigDecimal minimumAmount,
            BigDecimal maximumAmount,
            List<InputFieldSummary> inputFields
    ) {
        public ServiceSummary {
            inputFields = List.copyOf(inputFields);
        }
    }

    public record BillerSummary(
            UUID id,
            String code,
            String name,
            List<ServiceSummary> services
    ) {
        public BillerSummary {
            services = List.copyOf(services);
        }
    }

    @Transactional(readOnly = true)
    public List<BillerSummary> listActiveBillers() {
        List<BillerSummary> result = new ArrayList<>();

        for (Biller biller :
                billerRepository.findByStatus(Biller.Status.ACTIVE)) {
            List<ServiceSummary> activeServices = new ArrayList<>();

            for (BillerService service :
                    serviceRepository.findByBiller_IdAndActiveTrue(
                            biller.getId()
                    )) {
                List<InputFieldSummary> inputFields =
                        inputFieldRepository
                                .findByService_IdOrderByFieldNameAsc(
                                        service.getId()
                                )
                                .stream()
                                .map(field -> new InputFieldSummary(
                                        field.getFieldName(),
                                        field.getLabel(),
                                        field.getDataType(),
                                        field.isRequired(),
                                        field.getValidationRegex()
                                ))
                                .toList();

                activeServices.add(new ServiceSummary(
                        service.getId(),
                        service.getCode(),
                        service.getName(),
                        service.getMinimumAmount(),
                        service.getMaximumAmount(),
                        inputFields
                ));
            }

            result.add(new BillerSummary(
                    biller.getId(),
                    biller.getCode(),
                    biller.getName(),
                    activeServices
            ));
        }

        return List.copyOf(result);
    }
}