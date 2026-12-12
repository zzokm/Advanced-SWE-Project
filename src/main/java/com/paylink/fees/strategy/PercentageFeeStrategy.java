package com.paylink.fees.strategy;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** A percentage of the amount, rounded half up to two decimals, with a minimum fee. */
public class PercentageFeeStrategy implements FeeStrategy {

    private final BigDecimal rate;
    private final BigDecimal minimum;

    public PercentageFeeStrategy(BigDecimal rate, BigDecimal minimum) {
        this.rate = rate;
        this.minimum = minimum.setScale(2);
    }

    @Override
    public BigDecimal feeFor(BigDecimal billAmount) {
        BigDecimal percentage = billAmount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        return percentage.max(minimum);
    }
}
