package com.paylink.fees.strategy;

import java.math.BigDecimal;

/** A low fee up to and including a threshold, and a high fee above it. */
public class TieredFeeStrategy implements FeeStrategy {

    private final BigDecimal threshold;
    private final BigDecimal lowFee;
    private final BigDecimal highFee;

    public TieredFeeStrategy(BigDecimal threshold, BigDecimal lowFee, BigDecimal highFee) {
        this.threshold = threshold;
        this.lowFee = lowFee.setScale(2);
        this.highFee = highFee.setScale(2);
    }

    @Override
    public BigDecimal feeFor(BigDecimal billAmount) {
        return billAmount.compareTo(threshold) <= 0 ? lowFee : highFee;
    }
}
