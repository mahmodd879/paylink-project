package com.paylink.paylink.biller.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import(BillerCatalogQueryService.class)
class BillerCatalogQueryServiceTest {
    @Autowired
    private BillerCatalogQueryService queryService;

    @Autowired
    private BillerRepository billerRepository;

    @Autowired
    private BillerServiceRepository serviceRepository;

    @Test
    void listsOnlyActiveBillersAndTheirActiveServices() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 16, 9, 0);

        Biller activeBiller = billerRepository.saveAndFlush(new Biller(
                UUID.randomUUID(),
                "ACTIVE-BILLER",
                "Active Biller",
                Biller.Protocol.REST_JSON,
                now
        ));

        Biller disabledBiller = new Biller(
                UUID.randomUUID(),
                "DISABLED-BILLER",
                "Disabled Biller",
                Biller.Protocol.REST_JSON,
                now
        );
        disabledBiller.disable(now.plusMinutes(1));
        billerRepository.saveAndFlush(disabledBiller);

        BillerService activeService = new BillerService(
                UUID.randomUUID(),
                activeBiller,
                "ELECTRICITY",
                "Electricity",
                new BillerAmountRange(
                        new BigDecimal("10.00"),
                        new BigDecimal("500.00")
                )
        );

        BillerService disabledService = new BillerService(
                UUID.randomUUID(),
                activeBiller,
                "OLD-SERVICE",
                "Old Service",
                new BillerAmountRange(
                        new BigDecimal("1.00"),
                        new BigDecimal("100.00")
                )
        );
        disabledService.disable();

        BillerService serviceOfDisabledBiller = new BillerService(
                UUID.randomUUID(),
                disabledBiller,
                "WATER",
                "Water",
                new BillerAmountRange(
                        new BigDecimal("1.00"),
                        new BigDecimal("100.00")
                )
        );

        serviceRepository.saveAllAndFlush(List.of(
                activeService,
                disabledService,
                serviceOfDisabledBiller
        ));

        List<BillerCatalogQueryService.BillerSummary> result =
                queryService.listActiveBillers();

        assertEquals(1, result.size());
        assertEquals(activeBiller.getId(), result.get(0).id());
        assertEquals(
                List.of("ELECTRICITY"),
                result.get(0).services().stream()
                        .map(BillerCatalogQueryService.ServiceSummary::code)
                        .toList()
        );
    }
}