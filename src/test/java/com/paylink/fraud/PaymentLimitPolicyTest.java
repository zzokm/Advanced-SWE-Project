package com.paylink.fraud;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.accounts.api.CustomerProfile;
import com.paylink.payment.port.PaymentLimitPort.LimitCheck;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Section 2.6 limits and the exact messages from FR-18. */
class PaymentLimitPolicyTest {

    private static final UUID CUSTOMER = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
    private static final UUID PAYMENT = UUID.fromString("cccccccc-0000-0000-0000-000000000003");
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);

    private final CustomerProfile profiles = mock(CustomerProfile.class);
    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);

    private final PaymentLimitPolicy policy =
            new PaymentLimitPolicy(
                    profiles,
                    payments,
                    CLOCK,
                    new BigDecimal("5.00"),
                    new BigDecimal("10000.00"),
                    new BigDecimal("5000.00"),
                    new BigDecimal("30000.00"));

    @Test
    void aBillBelowFivePoundsIsRejectedWithTheStoryMessage() {
        spent("0.00");

        Optional<String> reason = policy.violation(check("4.99", "4.99"));

        assertThat(reason)
                .contains("Payment amount must be between 5.00 EGP and 10,000.00 EGP");
    }

    @Test
    void aBillAboveTenThousandPoundsIsRejected() {
        spent("0.00");

        assertThat(policy.violation(check("10000.01", "10000.01")))
                .contains("Payment amount must be between 5.00 EGP and 10,000.00 EGP");
    }

    @Test
    void aBillInsideTheRangeWhoseTotalExceedsTheMaximumIsAlsoRejected() {
        spent("0.00");

        // 9,999.00 bill + 2.50 fee = 10,001.50 total. FR-18 measures the total, the bill story
        // measures the bill; this policy satisfies both.
        assertThat(policy.violation(check("9999.00", "10001.50")))
                .contains("Payment amount must be between 5.00 EGP and 10,000.00 EGP");
    }

    @Test
    void aBasicCustomerOverTheDailyLimitIsRejectedWithTheExactMessage() {
        basic();
        spent("4800.00");

        Optional<String> reason = policy.violation(check("300.00", "300.00"));

        assertThat(reason).contains("Daily limit of 5,000.00 EGP exceeded for Basic verification");
    }

    @Test
    void aBasicCustomerAtExactlyTheDailyLimitIsStillAllowed() {
        basic();
        spent("4900.00");

        assertThat(policy.violation(check("100.00", "100.00"))).isEmpty();
    }

    @Test
    void aVerifiedCustomerCanSpendUpToThirtyThousand() {
        verified();
        spent("28000.00");

        assertThat(policy.violation(check("1500.00", "1500.00"))).isEmpty();
    }

    @Test
    void aVerifiedCustomerOverThirtyThousandIsRejectedAsVerified() {
        verified();
        spent("29900.00");

        assertThat(policy.violation(check("200.00", "200.00")))
                .contains("Daily limit of 30,000.00 EGP exceeded for Verified verification");
    }

    @Test
    void thePaymentBeingCheckedIsExcludedFromTodaysSpend() {
        basic();
        spent("0.00");

        policy.violation(check("100.00", "100.00"));

        verify(payments).sumSpendSince(eq(CUSTOMER), any(), eq(PAYMENT));
    }

    @Test
    void remainingDailyLimitNeverGoesNegative() {
        basic();
        spent("6000.00");

        assertThat(policy.remainingDailyLimit(CUSTOMER)).isEqualByComparingTo("0.00");
    }

    @Test
    void remainingDailyLimitSubtractsTodaysSpend() {
        basic();
        spent("1200.00");

        assertThat(policy.remainingDailyLimit(CUSTOMER)).isEqualByComparingTo("3800.00");
    }

    private void basic() {
        when(profiles.verificationLevel(CUSTOMER)).thenReturn(Optional.of("BASIC"));
    }

    private void verified() {
        when(profiles.verificationLevel(CUSTOMER)).thenReturn(Optional.of("VERIFIED"));
    }

    private void spent(String amount) {
        when(payments.sumSpendSince(eq(CUSTOMER), any(), any()))
                .thenReturn(new BigDecimal(amount));
    }

    private LimitCheck check(String bill, String total) {
        return new LimitCheck(CUSTOMER, PAYMENT, new BigDecimal(bill), new BigDecimal(total));
    }
}
