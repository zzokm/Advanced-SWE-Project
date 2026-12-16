package com.paylink.config.runtime;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Reads the values an admin changed at runtime (FR-24). Fees and limits ask it on every use, with
 * the value from the configuration files as fallback, so a change applies to the next payment
 * without a restart. Keys are listed in {@link ConfigKeys}.
 */
public interface RuntimeConfigPort {

    Optional<String> get(String key);

    default BigDecimal decimalOr(String key, BigDecimal fallback) {
        return get(key).map(BigDecimal::new).orElse(fallback);
    }

    default int intOr(String key, int fallback) {
        return get(key).map(Integer::parseInt).orElse(fallback);
    }

    default LocalDate dateOr(String key, LocalDate fallback) {
        return get(key).map(LocalDate::parse).orElse(fallback);
    }
}
