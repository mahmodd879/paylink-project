package com.paylink.paylink.biller.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class BillerCatalogRepositoryTest {
    @Autowired
    private BillerRepository billerRepository;

    @Autowired
    private BillerServiceRepository serviceRepository;

    @Autowired
    private BillerInputFieldRepository inputFieldRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesAndLoadsBillerWithActiveServicesAndInputFields() {
        Biller biller = billerRepository.saveAndFlush(new Biller(
                UUID.randomUUID(),
                "TEST-BILLER",
                "Test Biller",
                Biller.Protocol.REST_JSON,
                LocalDateTime.of(2026, 12, 16, 9, 0)
        ));

        BillerService activeService = serviceRepository.saveAndFlush(
                new BillerService(
                        UUID.randomUUID(),
                        biller,
                        "ELECTRICITY",
                        "Electricity",
                        new BillerAmountRange(
                                new BigDecimal("10.00"),
                                new BigDecimal("500.00")
                        )
                )
        );

        BillerService disabledService = new BillerService(
                UUID.randomUUID(),
                biller,
                "OLD-SERVICE",
                "Old Service",
                new BillerAmountRange(
                        new BigDecimal("1.00"),
                        new BigDecimal("100.00")
                )
        );
        disabledService.disable();
        serviceRepository.saveAndFlush(disabledService);

        inputFieldRepository.saveAllAndFlush(List.of(
                new BillerInputField(
                        UUID.randomUUID(),
                        activeService,
                        "meter_number",
                        "Meter number",
                        "STRING",
                        true,
                        "\\d{6,12}"
                ),
                new BillerInputField(
                        UUID.randomUUID(),
                        activeService,
                        "account_number",
                        "Account number",
                        "STRING",
                        true,
                        null
                )
        ));

        entityManager.clear();

        Biller loadedBiller = billerRepository.findByCode("TEST-BILLER")
                .orElseThrow();

        assertEquals(biller.getId(), loadedBiller.getId());
        assertEquals("Test Biller", loadedBiller.getName());

        List<BillerService> activeServices =
                serviceRepository.findByBiller_IdAndActiveTrue(
                        loadedBiller.getId()
                );

        assertEquals(1, activeServices.size());
        assertEquals("ELECTRICITY", activeServices.get(0).getCode());

        List<BillerInputField> fields =
                inputFieldRepository.findByService_IdOrderByFieldNameAsc(
                        activeServices.get(0).getId()
                );

        assertEquals(
                List.of("account_number", "meter_number"),
                fields.stream().map(BillerInputField::getFieldName).toList()
        );
    }
}