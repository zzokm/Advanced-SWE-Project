package com.paylink.fraud;

import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.fraud.persistence.AccountBlockEntity;
import com.paylink.fraud.persistence.AccountBlockRepository;
import com.paylink.support.port.AccountBlockPort;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** FR-21: Support blocks are stored where the velocity fraud check reads them. */
@Component
@Primary
public class FraudAccountBlockAdapter implements AccountBlockPort {

    private static final String REASON_PREFIX = VelocityFraudCheck.SUPPORT_BLOCK_PREFIX;
    private static final int REASON_MAX_LENGTH = 255 - REASON_PREFIX.length();

    private final CustomerRepository customers;
    private final AccountBlockRepository blocks;
    private final Clock clock;

    public FraudAccountBlockAdapter(
            CustomerRepository customers, AccountBlockRepository blocks, Clock clock) {
        this.customers = customers;
        this.blocks = blocks;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isBlocked(UUID customerId) {
        if (!customers.existsById(customerId)) {
            throw unknownCustomer(customerId);
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        return blocks.findById(customerId)
                .map(block -> block.getBlockedUntil().isAfter(now))
                .orElse(false);
    }

    @Override
    @Transactional
    public void block(UUID customerId, String reason) {
        requireCustomer(customerId);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required to block an account");
        }
        String clean = reason.trim();
        if (clean.length() > REASON_MAX_LENGTH) {
            clean = clean.substring(0, REASON_MAX_LENGTH);
        }
        OffsetDateTime until = OffsetDateTime.now(clock).plusYears(50);
        blocks.save(new AccountBlockEntity(customerId, until, REASON_PREFIX + clean));
    }

    @Override
    @Transactional
    public void unblock(UUID customerId) {
        requireCustomer(customerId);
        blocks.deleteById(customerId);
    }

    private void requireCustomer(UUID customerId) {
        if (!customers.existsById(customerId)) {
            throw unknownCustomer(customerId);
        }
    }

    private static IllegalArgumentException unknownCustomer(UUID customerId) {
        return new IllegalArgumentException("Unknown customer: " + customerId);
    }
}
