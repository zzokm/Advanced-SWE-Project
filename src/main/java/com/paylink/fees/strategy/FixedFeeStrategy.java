package com.paylink.fees.strategy;

import java.math.BigDecimal;

/** The same fee for every amount (electricity and water). */
public class FixedFeeStrategy implements FeeStrategy {

    private final BigDecimal fee;

    public FixedFeeStrategy(BigDecimal fee) {
        this.fee = fee.setScale(2);
    }

    @Override
    public BigDecimal feeFor(BigDecimal billAmount) {
        return fee;
    }
}
