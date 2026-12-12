package com.paylink.fees;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.fees.config.FeeProperties;
import com.paylink.fees.config.FeeProperties.Internet;
import com.paylink.fees.config.FeeProperties.Mobile;
import com.paylink.fees.service.CommissionService;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommissionServiceTest {

    private final CommissionService service =
            new CommissionService(
                    new FeeProperties(
                            new BigDecimal("2.50"),
                            new BigDecimal("2.50"),
                            new Mobile(new BigDecimal("0.015"), new BigDecimal("1.00")),
                            new Internet(
                                    new BigDecimal("200.00"),
                                    new BigDecimal("2.00"),
                                    new BigDecimal("4.00")),
                            new BigDecimal("0.40"),
                            List.of()));

    @Test
    void agentGetsFortyPercentOfTheFee() {
        assertThat(service.commissionOn(new BigDecimal("2.50"))).isEqualByComparingTo("1.00");
        assertThat(service.commissionOn(new BigDecimal("4.00"))).isEqualByComparingTo("1.60");
    }

    @Test
    void commissionRoundsHalfUp() {
        // 1.52 x 40% = 0.608, which rounds to 0.61
        assertThat(service.commissionOn(new BigDecimal("1.52"))).isEqualByComparingTo("0.61");
    }

    @Test
    void noFeeMeansNoCommission() {
        assertThat(service.commissionOn(new BigDecimal("0.00"))).isEqualByComparingTo("0.00");
    }
}
