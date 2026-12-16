package com.paylink.fraud;

import com.paylink.config.runtime.RuntimeConfigPort;
import com.paylink.fraud.persistence.AccountBlockEntity;
import com.paylink.fraud.persistence.AccountBlockRepository;
import com.paylink.payment.port.FraudCheckPort.FraudDecision;
import com.paylink.payment.port.FraudContext;
import com.paylink.payment.port.FraudRule;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

/**
 * Velocity rule from section 2.6 / FR-19: more than 5 payments in 60 seconds from one account
 * blocks it for 10 minutes. The numbers come from configuration, not from code.
 *
 * <p>Runs after {@code PaymentLimitFraudCheck} in the chain. A blocked account is refused here
 * before any money is held.
 */
@Service
@Order(2)
public class VelocityFraudCheck implements FraudRule {

    /** Marker stored in the block reason so support blocks can be shown without a fake date. */
    static final String SUPPORT_BLOCK_PREFIX = "SUPPORT: ";

    private final PaymentRepositoryPort payments;
    private final AccountBlockRepository blocks;
    private final Clock clock;
    private final RuntimeConfigPort config;
    private final int defaultMaxPayments;
    private final int defaultWindowSeconds;
    private final int defaultBlockMinutes;

    @Autowired
    public VelocityFraudCheck(
            PaymentRepositoryPort payments,
            AccountBlockRepository blocks,
            Clock clock,
            @Nullable RuntimeConfigPort config,
            @Value("${paylink.fraud.velocity.max-payments:5}") int maxPayments,
            @Value("${paylink.fraud.velocity.window-seconds:60}") int windowSeconds,
            @Value("${paylink.fraud.velocity.block-minutes:10}") int blockMinutes) {
        this.payments = payments;
        this.blocks = blocks;
        this.clock = clock;
        this.config = config == null ? key -> Optional.empty() : config;
        this.defaultMaxPayments = maxPayments;
        this.defaultWindowSeconds = windowSeconds;
        this.defaultBlockMinutes = blockMinutes;
    }

    /** Keeps direct unit construction working; production wiring supplies the config port. */
    public VelocityFraudCheck(
            PaymentRepositoryPort payments,
            AccountBlockRepository blocks,
            Clock clock,
            int maxPayments,
            int windowSeconds,
            int blockMinutes) {
        this(payments, blocks, clock, key -> java.util.Optional.empty(), maxPayments, windowSeconds,
                blockMinutes);
    }

    @Override
    public FraudDecision evaluate(FraudContext context) {
        UUID customerId = context.customerId();
        OffsetDateTime now = OffsetDateTime.now(clock);
        int maxPayments = config.intOr("fraud.velocity.max-payments", defaultMaxPayments);
        int windowSeconds = config.intOr("fraud.velocity.window-seconds", defaultWindowSeconds);
        int blockMinutes = config.intOr("fraud.velocity.block-minutes", defaultBlockMinutes);

        Optional<AccountBlockEntity> existing = blocks.findById(customerId);
        if (existing.isPresent() && existing.get().getBlockedUntil().isAfter(now)) {
            return FraudDecision.block(blockMessage(existing.get()));
        }
        existing.ifPresent(blocks::delete);

        long recent = payments.countByCustomerSince(customerId, now.minusSeconds(windowSeconds));
        if (recent > maxPayments) {
            OffsetDateTime until = now.plusMinutes(blockMinutes);
            String reason =
                    "More than "
                            + maxPayments
                            + " payments in "
                            + windowSeconds
                            + " seconds (FR-19)";
            blocks.save(new AccountBlockEntity(customerId, until, reason));
            return FraudDecision.block(
                    "Too many payments in a short time. Account blocked until " + until + ".");
        }
        return FraudDecision.allow();
    }

    private String blockMessage(AccountBlockEntity block) {
        String reason = block.getReason();
        if (reason != null && reason.startsWith(SUPPORT_BLOCK_PREFIX)) {
            return "Account blocked by support: " + reason.substring(SUPPORT_BLOCK_PREFIX.length());
        }
        return "Account is blocked until " + block.getBlockedUntil() + ": " + reason;
    }
}
