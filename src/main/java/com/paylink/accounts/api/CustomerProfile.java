package com.paylink.accounts.api;

import java.util.Optional;
import java.util.UUID;

/** Read-only customer information needed by other modules (for example payment limits). */
public interface CustomerProfile {

    /** BASIC or VERIFIED. Empty when the customer does not exist. */
    Optional<String> verificationLevel(UUID customerId);
}
