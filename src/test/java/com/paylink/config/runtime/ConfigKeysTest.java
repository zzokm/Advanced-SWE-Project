package com.paylink.config.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** FR-24: only known settings can change, and each value must fit its setting. */
class ConfigKeysTest {

    @ParameterizedTest
    @CsvSource({
        "fees.electricity,3,3.00",
        "fees.electricity,3.5,3.50",
        "fees.mobile.rate,0.02,0.02",
        "limits.basic-daily,7500,7500.00",
        "fraud.velocity.max-payments,8,8",
        "promotions.TOPUPNET.start,2026-12-01,2026-12-01"
    })
    @DisplayName("A valid value is accepted and stored in a fixed form")
    void validValuesAreNormalised(String key, String value, String expected) {
        assertThat(ConfigKeys.normalize(key, value)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "fees.electricity,-1",
        "fees.electricity,abc",
        "fees.electricity,2.555",
        "fees.mobile.rate,1.5",
        "fraud.velocity.max-payments,0",
        "fraud.velocity.max-payments,2.5",
        "promotions.TOPUPNET.start,2026-13-01",
        "promotions.top up.start,2026-12-01",
        "limits.basic-daily,"
    })
    @DisplayName("A value that does not fit its setting is rejected")
    void invalidValuesAreRejected(String key, String value) {
        assertThatThrownBy(() -> ConfigKeys.normalize(key, value))
                .isInstanceOf(InvalidConfigException.class);
    }

    @Test
    @DisplayName("A setting that is not on the list cannot be changed")
    void unknownKeyIsRejected() {
        assertThatThrownBy(() -> ConfigKeys.normalize("spring.datasource.password", "x"))
                .isInstanceOf(InvalidConfigException.class)
                .hasMessageContaining("cannot be changed");
    }
}
