package com.paylink.fees.api;

import java.math.BigDecimal;

/** The service fee for one payment, and whether a promotion made it free. */
public record FeeQuote(BigDecimal fee, boolean promotionApplied) {

    /** Bill amount plus fee: what leaves the customer's wallet. */
    public BigDecimal totalFor(BigDecimal billAmount) {
        return billAmount.add(fee);
    }
}
