package com.paylink.fees;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.fees.config.FeeProperties;
import com.paylink.fees.config.FeesConfiguration;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Proves the fee numbers come from configuration, not from code. */
class FeeConfigurationTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(FeesConfiguration.class);

    @Test
    void valuesComeFromThePropertiesFile() {
        runner.run(
                context -> {
                    FeeProperties fees = context.getBean(FeeProperties.class);
                    assertThat(fees.electricity()).isEqualByComparingTo("2.50");
                    assertThat(fees.water()).isEqualByComparingTo("2.50");
                    assertThat(fees.mobile().rate()).isEqualByComparingTo("0.015");
                    assertThat(fees.mobile().minimum()).isEqualByComparingTo("1.00");
                    assertThat(fees.internet().threshold()).isEqualByComparingTo("200.00");
                    assertThat(fees.internet().low()).isEqualByComparingTo("2.00");
                    assertThat(fees.internet().high()).isEqualByComparingTo("4.00");
                    assertThat(fees.commissionRate()).isEqualByComparingTo("0.40");
                    assertThat(fees.promotions()).isEmpty();
                });
    }

    @Test
    void aValueCanBeChangedWithoutTouchingCode() {
        runner.withPropertyValues("paylink.fees.electricity=3.00")
                .run(
                        context ->
                                assertThat(context.getBean(FeeProperties.class).electricity())
                                        .isEqualByComparingTo("3.00"));
    }

    @Test
    void aPromotionCanBeConfigured() {
        runner.withPropertyValues(
                        "paylink.fees.promotions[0].biller-code=TOPUPNET",
                        "paylink.fees.promotions[0].start=2026-12-01",
                        "paylink.fees.promotions[0].end=2026-12-07")
                .run(
                        context -> {
                            FeeProperties.Promotion promotion =
                                    context.getBean(FeeProperties.class).promotions().get(0);
                            assertThat(promotion.billerCode()).isEqualTo("TOPUPNET");
                            assertThat(promotion.start()).isEqualTo(LocalDate.of(2026, 12, 1));
                            assertThat(promotion.end()).isEqualTo(LocalDate.of(2026, 12, 7));
                        });
    }
}
