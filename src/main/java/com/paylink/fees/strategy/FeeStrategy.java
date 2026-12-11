package com.paylink.fees.strategy;

import java.math.BigDecimal;

/** Strategy pattern: one way of calculating a service fee. */
public interface FeeStrategy {

    BigDecimal feeFor(BigDecimal billAmount);
}
