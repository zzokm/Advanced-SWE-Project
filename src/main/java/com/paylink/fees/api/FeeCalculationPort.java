package com.paylink.fees.api;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Public interface of the Fees module (FR-16). */
public interface FeeCalculationPort {

    /**
     * Calculates the service fee. During a promotion for the biller the fee is 0.00.
     *
     * @param on the day of the payment, used to check promotion dates
     */
    FeeQuote calculate(
            ServiceCategory category, String billerCode, BigDecimal billAmount, LocalDate on);
}
