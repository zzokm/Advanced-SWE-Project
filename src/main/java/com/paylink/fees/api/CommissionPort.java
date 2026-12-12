package com.paylink.fees.api;

import java.math.BigDecimal;

/** Agent commission rule (FR-17). */
public interface CommissionPort {

    /** The agent's share of a service fee, rounded half up to two decimals. */
    BigDecimal commissionOn(BigDecimal fee);
}
