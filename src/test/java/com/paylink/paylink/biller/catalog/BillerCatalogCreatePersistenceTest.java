package com.paylink.paylink.biller.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.paylink.paylink.audit.AuditServiceImpl;

import com.paylink.paylink.audit.AuditLogRepository;

import com.paylink.paylink.audit.AuditAction;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditLog;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
@DataJpaTest(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Import({
        BillerCatalogService.class,
        AuditServiceImpl.class
})
class BillerCatalogCreatePersistenceTest {
    @Autowired
    private BillerCatalogService catalogService;

    @Autowired
    private BillerRepository billerRepository;

    @Autowired
    private BillerServiceRepository serviceRepository;

    @Autowired
    private BillerInputFieldRepository inputFieldRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private AuditLogRepository auditLogRepository;
    @Test
    void createBillerPersistsBillerServiceAndInputField() {
        CreateBillerCommand command = new CreateBillerCommand(
                "TEST-BILLER",
                "Test Biller",
                "REST_JSON",
                List.of(new CreateBillerCommand.ServiceCommand(
                        "ELECTRICITY",
                        "Electricity",
                        new BillerAmountRange(
                                new BigDecimal("10.00"),
                                new BigDecimal("500.00")
                        ),
                        List.of(new CreateBillerCommand.InputFieldCommand(
                                "meter_number",
                                "Meter number",
                                "STRING",
                                true,
                                "\\d{6,12}"
                        ))
                ))
        );

        catalogService.createBiller(command, "test-admin");
        entityManager.flush();

        assertEquals(1, billerRepository.count());
        assertEquals(1, serviceRepository.count());
        assertEquals(1, inputFieldRepository.count());
        assertEquals(2L, auditLogRepository.count());
    }
    @Test
void updateServicePersistsChangesAndAuditsOldAndNewValues() {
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

    catalogService.updateService(
            "TEST-BILLER",
            "ELECTRICITY",
            "Electricity Plus",
            new BillerAmountRange(
                    new BigDecimal("15.00"),
                    new BigDecimal("750.00")
            ),
            "test-admin"
    );

    entityManager.flush();
    entityManager.clear();

    BillerService updated = serviceRepository
            .findByBiller_IdAndCode(biller.getId(), "ELECTRICITY")
            .orElseThrow();

    assertEquals("Electricity Plus", updated.getName());
    assertEquals(
            0,
            new BigDecimal("15.00").compareTo(updated.getMinimumAmount())
    );
    assertEquals(
            0,
            new BigDecimal("750.00").compareTo(updated.getMaximumAmount())
    );

    List<AuditLog> logs = auditLogRepository.findAll();
    assertEquals(1, logs.size());

    AuditLog audit = logs.get(0);
    assertEquals(AuditAction.BILLER_SERVICE_UPDATED.name(), audit.getAction());
    assertEquals(AuditActorType.STAFF, audit.getActorType());
    assertEquals("test-admin", audit.getActorId());
    assertEquals("Electricity", audit.getDetails().get("oldName"));
    assertEquals("Electricity Plus", audit.getDetails().get("newName"));
    assertEquals("10.00", audit.getDetails().get("oldMinimumAmount"));
    assertEquals("15.00", audit.getDetails().get("newMinimumAmount"));
    assertEquals("500.00", audit.getDetails().get("oldMaximumAmount"));
    assertEquals("750.00", audit.getDetails().get("newMaximumAmount"));
}
@Test
void updateBillerPersistsNewNameAndAuditsOldAndNewValues() {
    billerRepository.saveAndFlush(new Biller(
            UUID.randomUUID(),
            "TEST-BILLER",
            "Test Biller",
            Biller.Protocol.REST_JSON,
            LocalDateTime.of(2026, 12, 16, 9, 0)
    ));

    catalogService.updateBiller(
            "TEST-BILLER",
            "Updated Biller",
            "test-admin"
    );

    entityManager.flush();
    entityManager.clear();

    Biller updated = billerRepository.findByCode("TEST-BILLER")
            .orElseThrow();

    assertEquals("Updated Biller", updated.getName());

    List<AuditLog> logs = auditLogRepository.findAll();
    assertEquals(1, logs.size());

    AuditLog audit = logs.get(0);
    assertEquals(AuditAction.BILLER_UPDATED.name(), audit.getAction());
    assertEquals(AuditActorType.STAFF, audit.getActorType());
    assertEquals("test-admin", audit.getActorId());
    assertEquals("Test Biller", audit.getDetails().get("oldName"));
    assertEquals("Updated Biller", audit.getDetails().get("newName"));
}
@Test
void disableBillerPersistsStatusAndAuditsChange() {
    billerRepository.saveAndFlush(new Biller(
            UUID.randomUUID(),
            "TEST-BILLER",
            "Test Biller",
            Biller.Protocol.REST_JSON,
            LocalDateTime.of(2026, 12, 16, 9, 0)
    ));

    catalogService.disableBiller("TEST-BILLER", "test-admin");

    entityManager.flush();
    entityManager.clear();

    Biller disabled = billerRepository.findByCode("TEST-BILLER")
            .orElseThrow();

    assertEquals(Biller.Status.DISABLED, disabled.getStatus());
    assertEquals(1L, auditLogRepository.count());

    AuditLog audit = auditLogRepository.findAll().get(0);
    assertEquals(AuditAction.BILLER_DISABLED.name(), audit.getAction());
    assertEquals(AuditActorType.STAFF, audit.getActorType());
    assertEquals("test-admin", audit.getActorId());
    assertEquals("ACTIVE", audit.getDetails().get("oldStatus"));
    assertEquals("DISABLED", audit.getDetails().get("newStatus"));
}
@Test
void disableServicePersistsStatusAndAuditsChange() {
    Biller biller = billerRepository.saveAndFlush(new Biller(
            UUID.randomUUID(),
            "TEST-BILLER",
            "Test Biller",
            Biller.Protocol.REST_JSON,
            LocalDateTime.of(2026, 12, 16, 9, 0)
    ));

    serviceRepository.saveAndFlush(new BillerService(
            UUID.randomUUID(),
            biller,
            "ELECTRICITY",
            "Electricity",
            new BillerAmountRange(
                    new BigDecimal("10.00"),
                    new BigDecimal("500.00")
            )
    ));

    catalogService.disableService(
            "TEST-BILLER",
            "ELECTRICITY",
            "test-admin"
    );

    entityManager.flush();
    entityManager.clear();

    BillerService disabled = serviceRepository
            .findByBiller_IdAndCode(biller.getId(), "ELECTRICITY")
            .orElseThrow();

    assertFalse(disabled.isActive());
    assertEquals(1L, auditLogRepository.count());

    AuditLog audit = auditLogRepository.findAll().get(0);
    assertEquals(AuditAction.BILLER_SERVICE_DISABLED.name(), audit.getAction());
    assertEquals(AuditActorType.STAFF, audit.getActorType());
    assertEquals("test-admin", audit.getActorId());
    assertEquals(Boolean.TRUE, audit.getDetails().get("oldActive"));
    assertEquals(Boolean.FALSE, audit.getDetails().get("newActive"));
}
}