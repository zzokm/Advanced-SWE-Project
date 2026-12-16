package com.paylink.fees.service;

import com.paylink.config.runtime.RuntimeConfigPort;
import com.paylink.fees.api.FeeCalculationPort;
import com.paylink.fees.api.FeeQuote;
import com.paylink.fees.api.ServiceCategory;
import com.paylink.fees.config.FeeProperties;
import com.paylink.fees.config.FeeProperties.Promotion;
import com.paylink.fees.strategy.FeeStrategy;
import com.paylink.fees.strategy.FixedFeeStrategy;
import com.paylink.fees.strategy.PercentageFeeStrategy;
import com.paylink.fees.strategy.TieredFeeStrategy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

/** Chooses the fee strategy for a service and applies promotions. */
@Service
public class FeeService implements FeeCalculationPort {

    private final FeeProperties properties;
    private final RuntimeConfigPort config;

    @Autowired
    public FeeService(FeeProperties properties, @Nullable RuntimeConfigPort config) {
        this.properties = properties;
        this.config = config == null ? key -> Optional.empty() : config;
    }

    /** Keeps direct unit construction working; production wiring supplies the config port. */
    public FeeService(FeeProperties properties) {
        this(properties, key -> Optional.empty());
    }

    @Override
    public FeeQuote calculate(
            ServiceCategory category, String billerCode, BigDecimal billAmount, LocalDate on) {
        if (billAmount == null || billAmount.signum() <= 0) {
            throw new IllegalArgumentException("Bill amount must be positive");
        }
        if (isPromotionActive(billerCode, on)) {
            return new FeeQuote(BigDecimal.ZERO.setScale(2), true);
        }
        return new FeeQuote(strategyFor(category).feeFor(billAmount), false);
    }

    /**
     * FR-24: read every fee value at calculation time so an admin override takes effect on the next
     * payment without a restart. The file values stay as fallbacks.
     */
    private FeeStrategy strategyFor(ServiceCategory category) {
        return switch (category) {
            case ELECTRICITY -> new FixedFeeStrategy(
                    config.decimalOr("fees.electricity", properties.electricity()));
            case WATER -> new FixedFeeStrategy(config.decimalOr("fees.water", properties.water()));
            case MOBILE_TOPUP -> new PercentageFeeStrategy(
                    config.decimalOr("fees.mobile.rate", properties.mobile().rate()),
                    config.decimalOr("fees.mobile.minimum", properties.mobile().minimum()));
            case INTERNET -> new TieredFeeStrategy(
                    config.decimalOr("fees.internet.threshold", properties.internet().threshold()),
                    config.decimalOr("fees.internet.low", properties.internet().low()),
                    config.decimalOr("fees.internet.high", properties.internet().high()));
        };
    }

    private boolean isPromotionActive(String billerCode, LocalDate on) {
        String normalizedCode = billerCode == null ? "" : billerCode.toUpperCase(Locale.ROOT);
        Optional<Promotion> override = runtimePromotion(normalizedCode);
        if (override.isPresent()) {
            Promotion promotion = override.get();
            return !on.isBefore(promotion.start()) && !on.isAfter(promotion.end());
        }
        return properties.promotions().stream()
                .anyMatch(
                        p ->
                                p.billerCode().equals(normalizedCode)
                                        && !on.isBefore(p.start())
                                        && !on.isAfter(p.end()));
    }

    private Optional<Promotion> runtimePromotion(String billerCode) {
        if (billerCode.isEmpty()) {
            return Optional.empty();
        }
        String prefix = "promotions." + billerCode + ".";
        Optional<LocalDate> start = config.get(prefix + "start").map(LocalDate::parse);
        Optional<LocalDate> end = config.get(prefix + "end").map(LocalDate::parse);
        if (start.isPresent() && end.isPresent()) {
            return Optional.of(new Promotion(billerCode, start.get(), end.get()));
        }
        Optional<Promotion> configured =
                properties.promotions().stream()
                        .filter(p -> p.billerCode().equals(billerCode))
                        .findFirst();
        if (configured.isPresent() && (start.isPresent() || end.isPresent())) {
            Promotion base = configured.get();
            return Optional.of(
                    new Promotion(
                            billerCode,
                            start.orElse(base.start()),
                            end.orElse(base.end())));
        }
        return Optional.empty();
    }
}
