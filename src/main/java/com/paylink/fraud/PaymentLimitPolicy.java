package com.paylink.fraud;

import com.paylink.accounts.api.CustomerProfile;
import com.paylink.payment.port.PaymentLimitPort;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Section 2.6 limits: 5.00 to 10,000.00 EGP for one payment, and 5,000.00 EGP per day for BASIC or
 * 30,000.00 EGP per day for VERIFIED customers.
 *
 * <p>Two team documents describe the single-payment limit slightly differently: the requirements
 * apply it to the bill amount, the fraud story applies it to the total. This policy satisfies both
 * by rejecting when the bill is outside the range <em>or</em> when the total would exceed the
 * maximum. The daily limit is always measured on the total the customer pays, as the story says.
 *
 * <p>Amounts rejected here become a {@code REJECTED} payment with the reason, not an HTTP 400, so
 * the customer can see why the payment did not happen.
 */
@Service
public class PaymentLimitPolicy implements PaymentLimitPort {

    private static final String VERIFIED = "VERIFIED";

    private final CustomerProfile profiles;
    private final PaymentRepositoryPort payments;
    private final Clock clock;
    private final BigDecimal singleMin;
    private final BigDecimal singleMax;
    private final BigDecimal basicDailyLimit;
    private final BigDecimal verifiedDailyLimit;

    public PaymentLimitPolicy(
            CustomerProfile profiles,
            PaymentRepositoryPort payments,
            Clock clock,
            @Value("${paylink.limits.single-min:5.00}") BigDecimal singleMin,
            @Value("${paylink.limits.single-max:10000.00}") BigDecimal singleMax,
            @Value("${paylink.limits.basic-daily:5000.00}") BigDecimal basicDailyLimit,
            @Value("${paylink.limits.verified-daily:30000.00}") BigDecimal verifiedDailyLimit) {
        this.profiles = profiles;
        this.payments = payments;
        this.clock = clock;
        this.singleMin = singleMin;
        this.singleMax = singleMax;
        this.basicDailyLimit = basicDailyLimit;
        this.verifiedDailyLimit = verifiedDailyLimit;
    }

    @Override
    public Optional<String> violation(LimitCheck check) {
        if (check.billAmount().compareTo(singleMin) < 0) {
            return Optional.of(singleRangeMessage());
        }
        if (check.billAmount().compareTo(singleMax) > 0
                || check.totalAmount().compareTo(singleMax) > 0) {
            return Optional.of(singleRangeMessage());
        }

        BigDecimal limit = dailyLimitFor(check.customerId());
        BigDecimal alreadyCommitted =
                payments.sumSpendSince(check.customerId(), startOfDay(), check.paymentId());
        if (alreadyCommitted.add(check.totalAmount()).compareTo(limit) > 0) {
            return Optional.of(
                    "Daily limit of "
                            + moneyText(limit)
                            + " EGP exceeded for "
                            + displayLevel(verificationLevel(check.customerId()))
                            + " verification");
        }
        return Optional.empty();
    }

    @Override
    public BigDecimal remainingDailyLimit(UUID customerId) {
        BigDecimal remaining =
                dailyLimitFor(customerId)
                        .subtract(payments.sumSpendSince(customerId, startOfDay(), null));
        return remaining.signum() < 0 ? money(BigDecimal.ZERO) : money(remaining);
    }

    private String singleRangeMessage() {
        return "Payment amount must be between "
                + moneyText(singleMin)
                + " EGP and "
                + moneyText(singleMax)
                + " EGP";
    }

    private BigDecimal dailyLimitFor(UUID customerId) {
        return VERIFIED.equalsIgnoreCase(verificationLevel(customerId))
                ? verifiedDailyLimit
                : basicDailyLimit;
    }

    private String verificationLevel(UUID customerId) {
        return profiles.verificationLevel(customerId).orElse("BASIC");
    }

    private OffsetDateTime startOfDay() {
        return LocalDate.now(clock).atStartOfDay(clock.getZone()).toOffsetDateTime();
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    /** 10000.00 is printed as 10,000.00 so the message matches the requirement text. */
    private String moneyText(BigDecimal amount) {
        return String.format(Locale.US, "%,.2f", amount);
    }

    private String displayLevel(String level) {
        String lower = level.toLowerCase(Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}
