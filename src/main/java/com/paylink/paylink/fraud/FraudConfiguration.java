package com.paylink.paylink.fraud;

import com.paylink.paylink.account.AccountService;
import com.paylink.paylink.account.VerificationLevel;
import com.paylink.paylink.payment.PaymentHistoryAdapter;
import com.paylink.paylink.payment.PaymentRepository;
import com.paylink.paylink.payment.port.FraudPort;
import com.paylink.paylink.payment.port.PaymentHistoryPort;
import com.paylink.paylink.settings.ConfigService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;

@Configuration
public class FraudConfiguration {

    private static final Logger log = LoggerFactory.getLogger(FraudConfiguration.class);

    @Bean
    public PaymentHistoryPort paymentHistoryPort(PaymentRepository payments, Clock clock) {
        return new PaymentHistoryAdapter(payments, clock);
    }

    @Bean
    public FraudPort fraudPort(AccountService accounts,
                               ConfigService config,
                               PaymentHistoryPort history,
                               Clock clock) {
        return build(
                accounts::isBlocked,
                accounts::getVerificationLevel,
                history,
                temporaryBlocker(),
                clock,
                config.getDecimal("fraud.single.min", new BigDecimal("5")),
                config.getDecimal("fraud.single.max", new BigDecimal("10000")),
                config.getDecimal("fraud.daily-limit.basic", new BigDecimal("5000")),
                config.getDecimal("fraud.daily-limit.verified", new BigDecimal("30000")),
                config.getDecimal("fraud.velocity.max-payments", new BigDecimal("5")).intValue(),
                config.getDecimal("fraud.velocity.window-seconds", new BigDecimal("60")).intValue(),
                config.getDecimal("fraud.velocity.block-minutes", new BigDecimal("10")).intValue());
    }

    // Used by tests with the default limits (no database needed).
    FraudPort fraudPort(Predicate<UUID> isBlocked,
                        Function<UUID, VerificationLevel> levelOf,
                        PaymentHistoryPort history,
                        BiConsumer<UUID, Instant> blocker,
                        Clock clock) {
        return build(isBlocked, levelOf, history, blocker, clock,
                new BigDecimal("5"), new BigDecimal("10000"),
                new BigDecimal("5000"), new BigDecimal("30000"),
                5, 60, 10);
    }

    private FraudPort build(Predicate<UUID> isBlocked,
                            Function<UUID, VerificationLevel> levelOf,
                            PaymentHistoryPort history,
                            BiConsumer<UUID, Instant> blocker,
                            Clock clock,
                            BigDecimal min, BigDecimal max,
                            BigDecimal basic, BigDecimal verified,
                            int maxPayments, int windowSeconds, int blockMinutes) {
        return new FraudService(List.of(
                new BlockedAccountRule(isBlocked),
                new SingleAmountRule(min, max),
                new DailyLimitRule(levelOf, history, basic, verified),
                new VelocityRule(history, blocker, clock, maxPayments,
                        Duration.ofSeconds(windowSeconds), Duration.ofMinutes(blockMinutes))));
    }

    private BiConsumer<UUID, Instant> temporaryBlocker() {
        return (customerId, until) ->
                log.warn("Velocity block requested for {} until {} (AccountService has no timed block yet)",
                        customerId, until);
    }
}