package com.paylink.config.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.paylink.accounts.api.CustomerProfile;
import com.paylink.fees.api.FeeQuote;
import com.paylink.fees.api.ServiceCategory;
import com.paylink.fees.config.FeeProperties;
import com.paylink.fees.config.FeeProperties.Internet;
import com.paylink.fees.config.FeeProperties.Mobile;
import com.paylink.fees.service.CommissionService;
import com.paylink.fees.service.FeeService;
import com.paylink.fraud.PaymentLimitPolicy;
import com.paylink.fraud.VelocityFraudCheck;
import com.paylink.fraud.persistence.AccountBlockEntity;
import com.paylink.fraud.persistence.AccountBlockRepository;
import com.paylink.payment.port.FraudContext;
import com.paylink.payment.port.PaymentLimitPort.LimitCheck;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * FR-24: the services ask RuntimeConfigPort on every use, so an admin change applies to the next
 * payment without a restart. The values from the configuration files are only fallbacks.
 */
class RuntimeConfigPropagationTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);
    private static final UUID CUSTOMER = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
    private static final UUID PAYMENT = UUID.fromString("cccccccc-0000-0000-0000-000000000003");
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);

    private final Map<String, String> values = new HashMap<>();
    private final RuntimeConfigPort config = key -> Optional.ofNullable(values.get(key));

    private static FeeProperties properties() {
        return new FeeProperties(
                new BigDecimal("2.50"),
                new BigDecimal("2.50"),
                new Mobile(new BigDecimal("0.015"), new BigDecimal("1.00")),
                new Internet(new BigDecimal("200.00"), new BigDecimal("2.00"), new BigDecimal("4.00")),
                new BigDecimal("0.40"),
                java.util.List.of());
    }

    @Test
    @DisplayName("A changed fee applies to the next calculation without a restart")
    void feeChangeAppliesImmediately() {
        FeeService fees = new FeeService(properties(), config);

        FeeQuote before = fees.calculate(ServiceCategory.ELECTRICITY, "ELECTROCO", new BigDecimal("350.00"), DAY);
        values.put("fees.electricity", "3.00");
        FeeQuote after = fees.calculate(ServiceCategory.ELECTRICITY, "ELECTROCO", new BigDecimal("350.00"), DAY);

        assertThat(before.fee()).isEqualByComparingTo("2.50");
        assertThat(after.fee()).isEqualByComparingTo("3.00");
    }

    @Test
    @DisplayName("A changed promotion window applies to the next calculation")
    void promotionChangeAppliesImmediately() {
        FeeService fees = new FeeService(properties(), config);
        BigDecimal bill = new BigDecimal("100.00");

        assertThat(
                        fees.calculate(ServiceCategory.MOBILE_TOPUP, "TOPUPNET", bill, DAY)
                                .promotionApplied())
                .isFalse();
        values.put("promotions.TOPUPNET.start", "2026-12-01");
        values.put("promotions.TOPUPNET.end", "2026-12-20");
        assertThat(fees.calculate(ServiceCategory.MOBILE_TOPUP, "TOPUPNET", bill, DAY).fee())
                .isEqualByComparingTo("0.00");
        values.put("promotions.TOPUPNET.end", "2026-12-09");
        assertThat(fees.calculate(ServiceCategory.MOBILE_TOPUP, "TOPUPNET", bill, DAY).fee())
                .isEqualByComparingTo("1.50");
    }

    @Test
    @DisplayName("A changed commission rate applies to the next calculation")
    void commissionRateAppliesImmediately() {
        CommissionService commissions = new CommissionService(properties(), config);
        BigDecimal fee = new BigDecimal("10.00");

        assertThat(commissions.commissionOn(fee)).isEqualByComparingTo("4.00");
        values.put("fees.commission-rate", "0.25");
        assertThat(commissions.commissionOn(fee)).isEqualByComparingTo("2.50");
    }

    @Test
    @DisplayName("A changed single-payment limit applies to the next check")
    void paymentLimitAppliesImmediately() {
        CustomerProfile profiles = mock(CustomerProfile.class);
        PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
        when(profiles.verificationLevel(CUSTOMER)).thenReturn(Optional.of("BASIC"));
        when(payments.sumSpendSince(eq(CUSTOMER), any(), any())).thenReturn(BigDecimal.ZERO);
        PaymentLimitPolicy policy =
                new PaymentLimitPolicy(
                        profiles,
                        payments,
                        CLOCK,
                        config,
                        new BigDecimal("5.00"),
                        new BigDecimal("10000.00"),
                        new BigDecimal("5000.00"),
                        new BigDecimal("30000.00"));

        LimitCheck check =
                new LimitCheck(CUSTOMER, PAYMENT, new BigDecimal("100.00"), new BigDecimal("100.00"));
        assertThat(policy.violation(check)).isEmpty();

        values.put("limits.single-min", "150.00");
        assertThat(policy.violation(check))
                .contains("Payment amount must be between 150.00 EGP and 10,000.00 EGP");
    }

    @Test
    @DisplayName("A changed velocity threshold and block length apply to the next check")
    void velocityRulesApplyImmediately() {
        PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
        AccountBlockRepository blocks = mock(AccountBlockRepository.class);
        when(blocks.findById(CUSTOMER)).thenReturn(Optional.empty());
        when(payments.countByCustomerSince(eq(CUSTOMER), any())).thenReturn(3L);
        VelocityFraudCheck check =
                new VelocityFraudCheck(payments, blocks, CLOCK, config, 5, 60, 10);
        FraudContext context =
                new FraudContext(
                        CUSTOMER,
                        UUID.randomUUID(),
                        PAYMENT,
                        new BigDecimal("100.00"),
                        new BigDecimal("100.00"));

        assertThat(check.evaluate(context).allowed()).isTrue();

        values.put("fraud.velocity.max-payments", "2");
        values.put("fraud.velocity.block-minutes", "3");
        assertThat(check.evaluate(context).allowed()).isFalse();

        ArgumentCaptor<AccountBlockEntity> saved = ArgumentCaptor.forClass(AccountBlockEntity.class);
        org.mockito.Mockito.verify(blocks).save(saved.capture());
        assertThat(saved.getValue().getBlockedUntil())
                .isEqualTo(OffsetDateTime.parse("2026-12-10T10:03:00Z"));
        assertThat(saved.getValue().getReason()).contains("More than 2 payments");
    }
}
