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
        return fraudPort(
                accounts::isBlocked,
                accounts::getVerificationLevel,
                history,
                temporaryBlocker(),
                clock,
                config);
    }

    // Used by tests with the default limits (no database needed).
    FraudPort fraudPort(Predicate<UUID> isBlocked,
                        Function<UUID, VerificationLevel> levelOf,
                        PaymentHistoryPort history,
                        BiConsumer<UUID, Instant> blocker,
                        Clock clock) {
        return build(isBlocked, levelOf, history, blocker, clock,
                new java.math.BigDecimal("5"), new java.math.BigDecimal("10000"),
                new java.math.BigDecimal("5000"), new java.math.BigDecimal("30000"),
                5, 60, 10);
    }

    private FraudPort fraudPort(Predicate<UUID> isBlocked,
                                Function<UUID, VerificationLevel> levelOf,
                                PaymentHistoryPort history,
                                BiConsumer<UUID, Instant> blocker,
                                Clock clock,
                                ConfigService config) {
        return build(isBlocked, levelOf, history, blocker, clock,
                config.getDecimal("fraud.single.min"),
                config.getDecimal("fraud.single.max"),
                config.getDecimal("fraud.daily-limit.basic"),
                config.getDecimal("fraud.daily-limit.verified"),
                config.getDecimal("fraud.velocity.max-payments").intValue(),
                config.getDecimal("fraud.velocity.window-seconds").intValue(),
                config.getDecimal("fraud.velocity.block-minutes").intValue());
    }

    private FraudPort build(Predicate<UUID> isBlocked,
                            Function<UUID, VerificationLevel> levelOf,
                            PaymentHistoryPort history,
                            BiConsumer<UUID, Instant> blocker,
                            Clock clock,
                            java.math.BigDecimal min, java.math.BigDecimal max,
                            java.math.BigDecimal basic, java.math.BigDecimal verified,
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