package com.paylink.support.adapter;

import com.paylink.fraud.persistence.AccountBlockEntity;
import com.paylink.fraud.persistence.AccountBlockRepository;
import com.paylink.support.port.AccountBlockPort;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Persists support block/unblock decisions in {@code fraud_account_blocks} so fraud checks enforce them. */
@Component("supportFraudAccountBlockAdapter")
public class FraudAccountBlockAdapter implements AccountBlockPort {

    private static final OffsetDateTime SUPPORT_BLOCK_UNTIL =
            OffsetDateTime.of(9999, 12, 31, 23, 59, 59, 0, ZoneOffset.UTC);

    private final AccountBlockRepository blocks;
    private final Clock clock;

    public FraudAccountBlockAdapter(AccountBlockRepository blocks, Clock clock) {
        this.blocks = blocks;
        this.clock = clock;
    }

    @Override
    public boolean isBlocked(UUID customerId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return blocks.findById(customerId)
                .map(block -> block.getBlockedUntil().isAfter(now))
                .orElse(false);
    }

    @Override
    @Transactional
    public void block(UUID customerId, String reason) {
        blocks.save(new AccountBlockEntity(customerId, SUPPORT_BLOCK_UNTIL, reason));
    }

    @Override
    @Transactional
    public void unblock(UUID customerId) {
        blocks.findById(customerId).ifPresent(blocks::delete);
    }
}
