package com.paylink.paylink.audit;

import com.paylink.paylink.wallet.BalanceBucket;
import com.paylink.paylink.wallet.LedgerEntry;
import com.paylink.paylink.wallet.LedgerEntryType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.IllegalTransactionStateException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class AuditServiceIntegrationTest {

    @Autowired
    private AuditService auditService;

    @Test
    void record_shouldRefuseToRunOutsideATransaction() {
        LedgerEntry entry = new LedgerEntry(
                UUID.randomUUID(),
                new BigDecimal("10.00"),
                BalanceBucket.AVAILABLE,
                LedgerEntryType.TOP_UP,
                null, null, null,
                "SYSTEM", "test", null,
                LocalDateTime.now()
        );

        assertThrows(
                IllegalTransactionStateException.class,
                () -> auditService.record(
                        AuditActorType.SYSTEM,
                        "SYSTEM",
                        AuditAction.WALLET_TOP_UP_CREDITED,
                        entry,
                        "test",
                        Map.of()
                )
        );
    }
}