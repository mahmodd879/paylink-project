package com.paylink.paylink.biller.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.paylink.paylink.payment.port.BillerCatalogPort;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.BillerServiceInfo;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import(JpaBillerCatalogAdapter.class)
class JpaBillerCatalogAdapterTest {
    @Autowired
    private BillerCatalogPort catalog;

    @Autowired
    private BillerRepository billerRepository;

    @Autowired
    private BillerServiceRepository serviceRepository;

    @Autowired
    private BillerInputFieldRepository inputFieldRepository;

    @Test
    void resolvesPersistedServiceWhenRequiredInputIsValid() {
        Biller biller = billerRepository.saveAndFlush(new Biller(
                UUID.randomUUID(),
                "TEST-BILLER",
                "Test Biller",
                Biller.Protocol.REST_JSON,
                LocalDateTime.of(2026, 12, 16, 9, 0)
        ));

        BillerService service = serviceRepository.saveAndFlush(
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

        inputFieldRepository.saveAndFlush(new BillerInputField(
                UUID.randomUUID(),
                service,
                "meter_number",
                "Meter number",
                "STRING",
                true,
                "\\d{6,12}"
        ));

        BillerKey key = new BillerKey("TEST-BILLER", "ELECTRICITY");
        BillerServiceInfo result = catalog.resolveService(
                key,
                Map.of("meter_number", "123456")
        );

        assertEquals(service.getId(), result.serviceId());
        assertEquals(key, result.biller());
    }
}