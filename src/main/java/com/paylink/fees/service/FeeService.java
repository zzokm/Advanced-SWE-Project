package com.paylink.fees.service;

import com.paylink.fees.api.FeeCalculationPort;
import com.paylink.fees.api.FeeQuote;
import com.paylink.fees.api.ServiceCategory;
import com.paylink.fees.config.FeeProperties;
import com.paylink.fees.strategy.FeeStrategy;
import com.paylink.fees.strategy.FixedFeeStrategy;
import com.paylink.fees.strategy.PercentageFeeStrategy;
import com.paylink.fees.strategy.TieredFeeStrategy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Chooses the fee strategy for a service and applies promotions. */
@Service
public class FeeService implements FeeCalculationPort {

    private final FeeProperties properties;
    private final Map<ServiceCategory, FeeStrategy> strategies = new EnumMap<>(ServiceCategory.class);

    public FeeService(FeeProperties properties) {
        this.properties = properties;
        strategies.put(ServiceCategory.ELECTRICITY, new FixedFeeStrategy(properties.electricity()));
        strategies.put(ServiceCategory.WATER, new FixedFeeStrategy(properties.water()));
        strategies.put(
                ServiceCategory.MOBILE_TOPUP,
                new PercentageFeeStrategy(
                        properties.mobile().rate(), properties.mobile().minimum()));
        strategies.put(
                ServiceCategory.INTERNET,
                new TieredFeeStrategy(
                        properties.internet().threshold(),
                        properties.internet().low(),
                        properties.internet().high()));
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
        return new FeeQuote(strategies.get(category).feeFor(billAmount), false);
    }

    private boolean isPromotionActive(String billerCode, LocalDate on) {
        return properties.promotions().stream()
                .anyMatch(
                        p ->
                                p.billerCode().equals(billerCode)
                                        && !on.isBefore(p.start())
                                        && !on.isAfter(p.end()));
    }
}
