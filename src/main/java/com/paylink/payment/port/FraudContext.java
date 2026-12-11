package com.paylink.payment.port;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What a fraud rule is allowed to know about one payment attempt (section 2.2 step 4, FR-18/FR-19).
 *
 * <p>Both amounts are passed because the rules use different ones: the single-payment limits apply
 * to the bill, the daily limit applies to the total the customer pays (bill + fee). Keeping them
 * separate stops a future rule from re-deriving money from another amount.
 */
public record FraudContext(
        UUID customerId,
        UUID walletId,
        UUID paymentId,
        BigDecimal billAmount,
        BigDecimal totalAmount) {}
