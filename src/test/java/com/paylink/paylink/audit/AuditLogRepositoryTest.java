package com.paylink.paylink.audit;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE
)
class AuditLogRepositoryTest {

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private EntityManager entityManager;

    private AuditLog createAuditLog(
            String actorId,
            String action,
            String entityType,
            String entityId
    ) {
        return new AuditLog(
                UUID.randomUUID(),
                AuditActorType.SYSTEM,
                actorId,
                action,
                entityType,
                entityId,
                null,
                "Repository integration test",
                null
        );
    }

    @Test
    void findByActorId_shouldReturnLogsForSpecificActor() {

        // Arrange
        AuditLog firstLog = createAuditLog(
                "SYSTEM-1", "WALLET_CREATED", "WALLET", "W-1"
        );

        AuditLog secondLog = createAuditLog(
                "SYSTEM-1", "TOPUP_CREATED", "TOPUP", "T-1"
        );

        AuditLog anotherActorLog = createAuditLog(
                "SYSTEM-2", "WALLET_CREATED", "WALLET", "W-2"
        );

        auditLogRepository.saveAllAndFlush(
                List.of(firstLog, anotherActorLog, secondLog)
        );

        entityManager.clear();

        // Act
        List<AuditLog> result =
                auditLogRepository.findByActorId("SYSTEM-1");

        // Assert
        assertEquals(2, result.size());

        assertTrue(result.stream().anyMatch(
                log -> log.getAuditLogId().equals(firstLog.getAuditLogId())
        ));

        assertTrue(result.stream().anyMatch(
                log -> log.getAuditLogId().equals(secondLog.getAuditLogId())
        ));
    }

    @Test
    void findByAction_shouldReturnLogsWithSpecificAction() {

        // Arrange
        AuditLog firstLog = createAuditLog(
                "SYSTEM-1", "WALLET_CREATED", "WALLET", "W-1"
        );

        AuditLog secondLog = createAuditLog(
                "SYSTEM-2", "WALLET_CREATED", "WALLET", "W-2"
        );

        AuditLog anotherActionLog = createAuditLog(
                "SYSTEM-1", "TOPUP_CREATED", "TOPUP", "T-1"
        );

        auditLogRepository.saveAllAndFlush(
                List.of(firstLog, secondLog, anotherActionLog)
        );

        entityManager.clear();

        // Act
        List<AuditLog> result =
                auditLogRepository.findByAction("WALLET_CREATED");

        // Assert
        assertEquals(2, result.size());

        assertTrue(result.stream().allMatch(
                log -> log.getAction().equals("WALLET_CREATED")
        ));
    }

    @Test
    void findByEntityTypeAndEntityId_shouldReturnMatchingLogs() {

        // Arrange
        AuditLog firstLog = createAuditLog(
                "SYSTEM-1", "WALLET_CREATED", "WALLET", "W-1"
        );

        AuditLog secondLog = createAuditLog(
                "SYSTEM-2", "WALLET_BLOCKED", "WALLET", "W-1"
        );

        AuditLog anotherEntityLog = createAuditLog(
                "SYSTEM-1", "WALLET_CREATED", "WALLET", "W-2"
        );

        auditLogRepository.saveAllAndFlush(
                List.of(firstLog, secondLog, anotherEntityLog)
        );

        entityManager.clear();

        // Act
        List<AuditLog> result =
                auditLogRepository.findByEntityTypeAndEntityId(
                        "WALLET",
                        "W-1"
                );

        // Assert
        assertEquals(2, result.size());

        assertTrue(result.stream().allMatch(
                log -> log.getEntityType().equals("WALLET")
                        && log.getEntityId().equals("W-1")
        ));
    }

    @Test
    void findByCreatedAtBetweenOrderByCreatedAtAsc_shouldReturnLogsInRange() {

        // Arrange
        AuditLog firstLog = createAuditLog(
                "SYSTEM-1", "WALLET_CREATED", "WALLET", "W-1"
        );

        AuditLog secondLog = createAuditLog(
                "SYSTEM-1", "TOPUP_CREATED", "TOPUP", "T-1"
        );

        auditLogRepository.saveAndFlush(firstLog);
        auditLogRepository.saveAndFlush(secondLog);

        LocalDateTime start = firstLog.getCreatedAt().minusSeconds(1);
        LocalDateTime end = secondLog.getCreatedAt().plusSeconds(1);

        entityManager.clear();

        // Act
        List<AuditLog> result =
                auditLogRepository.findByCreatedAtBetweenOrderByCreatedAtAsc(
                        start,
                        end
                );

        // Assert
        assertEquals(2, result.size());

        assertFalse(
                result.get(0).getCreatedAt()
                        .isAfter(result.get(1).getCreatedAt())
        );
    }
}