package com.paylink.paylink.biller.catalog;

import com.paylink.paylink.audit.AuditAction;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BillerCatalogService {
    private final BillerRepository billerRepository;
    private final BillerServiceRepository serviceRepository;
    private final BillerInputFieldRepository inputFieldRepository;
    private final AuditService auditService;

    public BillerCatalogService(
            BillerRepository billerRepository,
            BillerServiceRepository serviceRepository,
            BillerInputFieldRepository inputFieldRepository,
            AuditService auditService
    ) {
        this.billerRepository =
                Objects.requireNonNull(billerRepository, "billerRepository");
        this.serviceRepository =
                Objects.requireNonNull(serviceRepository, "serviceRepository");
        this.inputFieldRepository = Objects.requireNonNull(
                inputFieldRepository,
                "inputFieldRepository"
        );
        this.auditService = Objects.requireNonNull(auditService, "auditService");
    }

    @Transactional
    public void createBiller(CreateBillerCommand command, String actorId) {
        Biller.Protocol protocol = validate(command, actorId);

        if (billerRepository.findByCode(command.code()).isPresent()) {
            throw new IllegalArgumentException("Biller code already exists");
        }

        LocalDateTime now = LocalDateTime.now();
        Biller biller = billerRepository.save(new Biller(
                UUID.randomUUID(),
                command.code(),
                command.name(),
                protocol,
                now
        ));

        auditService.record(
                AuditActorType.STAFF,
                actorId,
                AuditAction.BILLER_CREATED,
                "BILLER",
                biller.getId().toString(),
                "Biller created",
                Map.of(
                        "code", biller.getCode(),
                        "name", biller.getName(),
                        "protocol", biller.getProtocol().name(),
                        "serviceCount", command.services().size()
                )
        );

        for (CreateBillerCommand.ServiceCommand serviceCommand
                : command.services()) {
            BillerService service = serviceRepository.save(
                    new BillerService(
                            UUID.randomUUID(),
                            biller,
                            serviceCommand.code(),
                            serviceCommand.name(),
                            serviceCommand.amountRange()
                    )
            );

            List<String> fieldNames = new ArrayList<>();
            for (CreateBillerCommand.InputFieldCommand fieldCommand
                    : serviceCommand.inputFields()) {
                BillerInputField field = inputFieldRepository.save(
                        new BillerInputField(
                                UUID.randomUUID(),
                                service,
                                fieldCommand.fieldName(),
                                fieldCommand.label(),
                                fieldCommand.dataType(),
                                fieldCommand.required(),
                                fieldCommand.validationRegex()
                        )
                );
                fieldNames.add(field.getFieldName());
            }

            auditService.record(
                    AuditActorType.STAFF,
                    actorId,
                    AuditAction.BILLER_SERVICE_CREATED,
                    "BILLER_SERVICE",
                    service.getId().toString(),
                    "Biller service created",
                    Map.of(
                            "billerId", biller.getId().toString(),
                            "code", service.getCode(),
                            "name", service.getName(),
                            "minimumAmount",
                            service.getMinimumAmount().toPlainString(),
                            "maximumAmount",
                            service.getMaximumAmount().toPlainString(),
                            "inputFields", List.copyOf(fieldNames)
                    )
            );
        }
    }
        @Transactional
    public void updateService(
            String billerCode,
            String serviceCode,
            String name,
            BillerAmountRange amountRange,
            String actorId
    ) {
        requireText(billerCode, "biller code", 30);
        requireText(serviceCode, "service code", 30);
        requireText(actorId, "actor ID", 50);

        Biller biller = billerRepository.findByCode(billerCode)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Biller not found: " + billerCode
                ));

        BillerService service = serviceRepository
                .findByBiller_IdAndCode(biller.getId(), serviceCode)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Biller service not found: "
                                + billerCode + "/" + serviceCode
                ));

        String oldName = service.getName();
        String oldMinimumAmount =
                service.getMinimumAmount().toPlainString();
        String oldMaximumAmount =
                service.getMaximumAmount().toPlainString();

        service.update(name, amountRange);
        serviceRepository.save(service);

        auditService.record(
                AuditActorType.STAFF,
                actorId,
                AuditAction.BILLER_SERVICE_UPDATED,
                "BILLER_SERVICE",
                service.getId().toString(),
                "Biller service updated",
                Map.of(
                        "oldName", oldName,
                        "newName", service.getName(),
                        "oldMinimumAmount", oldMinimumAmount,
                        "newMinimumAmount",
                        service.getMinimumAmount().toPlainString(),
                        "oldMaximumAmount", oldMaximumAmount,
                        "newMaximumAmount",
                        service.getMaximumAmount().toPlainString()
                )
        );
    }
@Transactional
public void updateBiller(
        String billerCode,
        String name,
        String actorId
) {
    requireText(billerCode, "biller code", 30);
    requireText(name, "biller name", 100);
    requireText(actorId, "actor ID", 50);

    Biller biller = billerRepository.findByCode(billerCode)
            .orElseThrow(() -> new IllegalArgumentException(
                    "Biller not found: " + billerCode
            ));

    String oldName = biller.getName();

    biller.rename(name, LocalDateTime.now());
    billerRepository.save(biller);

    auditService.record(
            AuditActorType.STAFF,
            actorId,
            AuditAction.BILLER_UPDATED,
            "BILLER",
            biller.getId().toString(),
            "Biller updated",
            Map.of(
                    "oldName", oldName,
                    "newName", biller.getName()
            )
    );
}
@Transactional
public void disableBiller(String billerCode, String actorId) {
    requireText(billerCode, "biller code", 30);
    requireText(actorId, "actor ID", 50);

    Biller biller = billerRepository.findByCode(billerCode)
            .orElseThrow(() -> new IllegalArgumentException(
                    "Biller not found: " + billerCode
            ));

    String oldStatus = biller.getStatus().name();
    biller.disable(LocalDateTime.now());
    billerRepository.save(biller);

    auditService.record(
            AuditActorType.STAFF,
            actorId,
            AuditAction.BILLER_DISABLED,
            "BILLER",
            biller.getId().toString(),
            "Biller disabled",
            Map.of(
                    "oldStatus", oldStatus,
                    "newStatus", biller.getStatus().name()
            )
    );
}
@Transactional
public void disableService(
        String billerCode,
        String serviceCode,
        String actorId
) {
    requireText(billerCode, "biller code", 30);
    requireText(serviceCode, "service code", 30);
    requireText(actorId, "actor ID", 50);

    Biller biller = billerRepository.findByCode(billerCode)
            .orElseThrow(() -> new IllegalArgumentException(
                    "Biller not found: " + billerCode
            ));

    BillerService service = serviceRepository
            .findByBiller_IdAndCode(biller.getId(), serviceCode)
            .orElseThrow(() -> new IllegalArgumentException(
                    "Biller service not found: "
                            + billerCode + "/" + serviceCode
            ));

    boolean oldActive = service.isActive();

    service.disable();
    serviceRepository.save(service);

    auditService.record(
            AuditActorType.STAFF,
            actorId,
            AuditAction.BILLER_SERVICE_DISABLED,
            "BILLER_SERVICE",
            service.getId().toString(),
            "Biller service disabled",
            Map.of(
                    "billerId", biller.getId().toString(),
                    "oldActive", oldActive,
                    "newActive", service.isActive()
            )
    );
}

    private Biller.Protocol validate(
            CreateBillerCommand command,
            String actorId
    ) {
        if (actorId == null || actorId.isBlank()) {
            throw new IllegalArgumentException("Actor ID is required");
        }
        if (command == null) {
            throw new IllegalArgumentException("Biller data is required");
        }

        requireText(command.code(), "biller code", 30);
        requireText(command.name(), "biller name", 100);
        requireText(command.protocol(), "biller protocol", 15);

        Biller.Protocol protocol;
        try {
            protocol = Biller.Protocol.valueOf(command.protocol());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Unsupported biller protocol",
                    exception
            );
        }

        if (command.services() == null || command.services().isEmpty()) {
            throw new IllegalArgumentException(
                    "A biller must have at least one service"
            );
        }

        for (CreateBillerCommand.ServiceCommand service
                : command.services()) {
            if (service == null) {
                throw new IllegalArgumentException(
                        "Service data is required"
                );
            }
            requireText(service.code(), "service code", 30);
            requireText(service.name(), "service name", 100);

            if (service.amountRange() == null) {
                throw new IllegalArgumentException(
                        "Service amount range is required"
                );
            }
            if (service.inputFields() == null) {
                throw new IllegalArgumentException(
                        "Service input fields are required"
                );
            }

            for (CreateBillerCommand.InputFieldCommand field
                    : service.inputFields()) {
                if (field == null) {
                    throw new IllegalArgumentException(
                            "Input field data is required"
                    );
                }
                requireText(field.fieldName(), "input field name", 50);
                requireText(field.label(), "input field label", 100);
                requireText(field.dataType(), "input field data type", 15);

                String regex = field.validationRegex();
                if (regex != null) {
                    if (regex.length() > 255) {
                        throw new IllegalArgumentException(
                                "Validation regex exceeds 255 characters"
                        );
                    }
                    Pattern.compile(regex);
                }
            }
        }

        return protocol;
    }

    private static void requireText(
            String value,
            String fieldName,
            int maxLength
    ) {
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw new IllegalArgumentException("Invalid " + fieldName);
        }
    }
}