package com.paylink.fees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.fees.api.FeeQuote;
import com.paylink.fees.api.ServiceCategory;
import com.paylink.fees.config.FeeProperties;
import com.paylink.fees.config.FeeProperties.Internet;
import com.paylink.fees.config.FeeProperties.Mobile;
import com.paylink.fees.config.FeeProperties.Promotion;
import com.paylink.fees.service.FeeService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class FeeServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);

    private FeeService serviceWith(List<Promotion> promotions) {
        return new FeeService(
                new FeeProperties(
                        new BigDecimal("2.50"),
                        new BigDecimal("2.50"),
                        new Mobile(new BigDecimal("0.015"), new BigDecimal("1.00")),
                        new Internet(
                                new BigDecimal("200.00"),
                                new BigDecimal("2.00"),
                                new BigDecimal("4.00")),
                        new BigDecimal("0.40"),
                        promotions));
    }

    private FeeQuote quote(ServiceCategory category, String biller, String amount) {
        return serviceWith(List.of()).calculate(category, biller, new BigDecimal(amount), DAY);
    }

    @Test
    void electricityAndWaterHaveAFixedFee() {
        assertThat(quote(ServiceCategory.ELECTRICITY, "ELECTROCO", "350.00").fee())
                .isEqualByComparingTo("2.50");
        assertThat(quote(ServiceCategory.WATER, "AQUACO", "12.00").fee())
                .isEqualByComparingTo("2.50");
    }

    @Test
    void totalIsBillPlusFee() {
        FeeQuote quote = quote(ServiceCategory.ELECTRICITY, "ELECTROCO", "350.00");

        assertThat(quote.totalFor(new BigDecimal("350.00"))).isEqualByComparingTo("352.50");
    }

    @Test
    void mobileTopUpFeeIsOnePointFivePercent() {
        assertThat(quote(ServiceCategory.MOBILE_TOPUP, "TOPUPNET", "100.00").fee())
                .isEqualByComparingTo("1.50");
        assertThat(quote(ServiceCategory.MOBILE_TOPUP, "TOPUPNET", "1000.00").fee())
                .isEqualByComparingTo("15.00");
    }

    @Test
    void mobileTopUpFeeHasAMinimumOfOneEgp() {
        assertThat(quote(ServiceCategory.MOBILE_TOPUP, "TOPUPNET", "20.00").fee())
                .isEqualByComparingTo("1.00");
        assertThat(quote(ServiceCategory.MOBILE_TOPUP, "TOPUPNET", "33.33").fee())
                .isEqualByComparingTo("1.00");
    }

    @Test
    void mobileTopUpFeeRoundsHalfUp() {
        // 101.00 x 1.5% = 1.515, which rounds up to 1.52
        assertThat(quote(ServiceCategory.MOBILE_TOPUP, "TOPUPNET", "101.00").fee())
                .isEqualByComparingTo("1.52");
    }

    @Test
    void internetFeeIsTiered() {
        assertThat(quote(ServiceCategory.INTERNET, "NETCO", "50.00").fee())
                .isEqualByComparingTo("2.00");
        assertThat(quote(ServiceCategory.INTERNET, "NETCO", "200.00").fee())
                .isEqualByComparingTo("2.00");
        assertThat(quote(ServiceCategory.INTERNET, "NETCO", "200.01").fee())
                .isEqualByComparingTo("4.00");
        assertThat(quote(ServiceCategory.INTERNET, "NETCO", "250.00").fee())
                .isEqualByComparingTo("4.00");
    }

    @Test
    void promotionMakesTheFeeZeroForThatBillerOnly() {
        FeeService service =
                serviceWith(
                        List.of(
                                new Promotion(
                                        "TOPUPNET",
                                        LocalDate.of(2026, 12, 1),
                                        LocalDate.of(2026, 12, 7))));
        BigDecimal amount = new BigDecimal("100.00");

        FeeQuote promo =
                service.calculate(
                        ServiceCategory.MOBILE_TOPUP, "TOPUPNET", amount, LocalDate.of(2026, 12, 3));
        FeeQuote other =
                service.calculate(
                        ServiceCategory.ELECTRICITY, "ELECTROCO", amount, LocalDate.of(2026, 12, 3));

        assertThat(promo.fee()).isEqualByComparingTo("0.00");
        assertThat(promo.promotionApplied()).isTrue();
        assertThat(other.fee()).isEqualByComparingTo("2.50");
        assertThat(other.promotionApplied()).isFalse();
    }

    @Test
    void promotionIncludesItsFirstAndLastDayButNotTheDaysAround() {
        FeeService service =
                serviceWith(
                        List.of(
                                new Promotion(
                                        "TOPUPNET",
                                        LocalDate.of(2026, 12, 1),
                                        LocalDate.of(2026, 12, 7))));
        BigDecimal amount = new BigDecimal("100.00");

        assertThat(feeOn(service, amount, LocalDate.of(2026, 11, 30))).isEqualByComparingTo("1.50");
        assertThat(feeOn(service, amount, LocalDate.of(2026, 12, 1))).isEqualByComparingTo("0.00");
        assertThat(feeOn(service, amount, LocalDate.of(2026, 12, 7))).isEqualByComparingTo("0.00");
        assertThat(feeOn(service, amount, LocalDate.of(2026, 12, 8))).isEqualByComparingTo("1.50");
    }

    private BigDecimal feeOn(FeeService service, BigDecimal amount, LocalDate day) {
        return service.calculate(ServiceCategory.MOBILE_TOPUP, "TOPUPNET", amount, day).fee();
    }

    @Test
    void zeroOrNegativeAmountsAreRejected() {
        assertThatThrownBy(() -> quote(ServiceCategory.WATER, "AQUACO", "0.00"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> quote(ServiceCategory.WATER, "AQUACO", "-5.00"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
