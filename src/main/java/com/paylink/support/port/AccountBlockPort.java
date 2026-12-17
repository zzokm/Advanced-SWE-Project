package com.paylink.support.port;

import java.util.UUID;

/**
 * Blocks and unblocks a customer account for the fraud check (FR-21). Provided by the Fraud module.
 * An implementation should refuse an unknown customer.
 */
public interface AccountBlockPort {

    boolean isBlocked(UUID customerId);

    void block(UUID customerId, String reason);

    void unblock(UUID customerId);
}
