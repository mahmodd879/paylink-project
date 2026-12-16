package com.paylink.paylink.fees;

import com.paylink.paylink.audit.AuditAction;
import com.paylink.paylink.audit.AuditActorType;
import com.paylink.paylink.audit.AuditService;
import com.paylink.paylink.payment.port.BillerKey;
import com.paylink.paylink.payment.port.FeeBreakdown;
import com.paylink.paylink.payment.port.FeePort;
import com.paylink.paylink.settings.ConfigService;
import com.paylink.paylink.settings.InMemorySettingStore;
import com.paylink.paylink.wallet.LedgerEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FeesConfigurationTest {

    static class NoOpAuditService implements AuditService {
        @Override
        public void record(AuditActorType t, String id, AuditAction a,
                           LedgerEntry e, String reason, Map<String, Object> d) { }

        @Override
        public void record(AuditActorType t, String id, AuditAction a,
                           String entityType, String entityId, String reason,
                           Map<String, Object> d) { }

        @Override
        public void recordRejected(AuditActorType t, String id, AuditAction a,
                                   String entityType, String entityId, String reason,
                                   Map<String, Object> d) { }
    }

    private final InMemorySettingStore store = new InMemorySettingStore();
    private final ConfigService config = new ConfigService(store, new NoOpAuditService());
    private FeePort feePort;

    @BeforeEach
    void setUp() {
        store.save("fee.fixed.amount", "2.50");
        store.save("fee.percentage.rate", "0.015");
        store.save("fee.percentage.min", "1.00");
        store.save("fee.tiered.threshold", "200");
        store.save("fee.tiered.low", "2.00");
        store.save("fee.tiered.high", "4.00");
        store.save("fee.commission.rate", "0.40");

        feePort = new FeesConfiguration().feePort(config);
    }

    @Test
    void electricityUsesFixedFeeFromConfig() {
        FeeBreakdown b = feePort.calculateFee(new BillerKey("ELECTROCO", "ELECTRICITY"), new BigDecimal("350.00"));

        assertEquals(new BigDecimal("2.50"), b.fee());
        assertEquals(new BigDecimal("352.50"), b.total());
    }

    @Test
    void waterUsesFixedFeeFromConfig() {
        FeeBreakdown b = feePort.calculateFee(new BillerKey("AQUACO", "WATER"), new BigDecimal("100.00"));

        assertEquals(new BigDecimal("2.50"), b.fee());
        assertEquals(new BigDecimal("102.50"), b.total());
    }

    @Test
    void mobileUsesPercentageFromConfig() {
        FeeBreakdown b = feePort.calculateFee(new BillerKey("TOPUPNET", "MOBILE"), new BigDecimal("200.00"));

        assertEquals(new BigDecimal("3.00"), b.fee());
        assertEquals(new BigDecimal("203.00"), b.total());
    }

    @Test
    void internetUsesTieredFeeFromConfig() {
        FeeBreakdown b = feePort.calculateFee(new BillerKey("FIBERNET", "INTERNET"), new BigDecimal("300.00"));

        assertEquals(new BigDecimal("4.00"), b.fee());
        assertEquals(new BigDecimal("304.00"), b.total());
    }

    @Test
    void commissionUsesRateFromConfig() {
        FeeBreakdown b = new FeeBreakdown(new BigDecimal("2.50"), new BigDecimal("352.50"));

        assertEquals(new BigDecimal("1.00"), feePort.commission(b));
    }
}