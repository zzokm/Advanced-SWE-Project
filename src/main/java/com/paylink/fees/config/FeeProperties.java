package com.paylink.fees.config;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Fee rules read from configuration (prefix paylink.fees). */
@ConfigurationProperties(prefix = "paylink.fees")
public record FeeProperties(
        BigDecimal electricity,
        BigDecimal water,
        Mobile mobile,
        Internet internet,
        BigDecimal commissionRate,
        List<Promotion> promotions) {

    public FeeProperties {
        promotions = promotions == null ? List.of() : List.copyOf(promotions);
    }

    public record Mobile(BigDecimal rate, BigDecimal minimum) {}

    public record Internet(BigDecimal threshold, BigDecimal low, BigDecimal high) {}

    /** Fee is 0 for this biller from start to end, both days included. */
    public record Promotion(String billerCode, LocalDate start, LocalDate end) {}
}
