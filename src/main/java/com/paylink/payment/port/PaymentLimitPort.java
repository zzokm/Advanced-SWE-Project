package com.paylink.payment.port;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * Single-payment and daily payment limits (section 2.6, FR-18).
 *
 * <p>Payment uses it twice: before holding money, through {@code FraudCheckChain}, and during a
 * bill inquiry so the customer sees a rejection before any payment exists. The inquiry path must
 * not run the velocity rule, which is why limits have their own small port.
 */
public interface PaymentLimitPort {

    /** First violated limit, or empty when the amounts are allowed. */
    Optional<String> violation(LimitCheck check);

    /** Remaining daily allowance for the customer, never negative. */
    BigDecimal remainingDailyLimit(UUID customerId);

    /** One candidate payment, either created or only previewed by an inquiry. */
    record LimitCheck(
            UUID customerId,
            UUID paymentId,
            BigDecimal billAmount,
            BigDecimal totalAmount) {}
}
