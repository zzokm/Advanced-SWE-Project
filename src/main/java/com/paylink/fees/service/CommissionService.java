package com.paylink.fees.service;

import com.paylink.config.runtime.RuntimeConfigPort;
import com.paylink.fees.api.CommissionPort;
import com.paylink.fees.config.FeeProperties;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

@Service
public class CommissionService implements CommissionPort {

    private final RuntimeConfigPort config;
    private final BigDecimal defaultRate;

    @Autowired
    public CommissionService(FeeProperties properties, @Nullable RuntimeConfigPort config) {
        this.defaultRate = properties.commissionRate();
        this.config = config == null ? key -> Optional.empty() : config;
    }

    /** Keeps direct unit construction working; production wiring supplies the config port. */
    public CommissionService(FeeProperties properties) {
        this(properties, key -> Optional.empty());
    }

    @Override
    public BigDecimal commissionOn(BigDecimal fee) {
        BigDecimal rate = config.decimalOr("fees.commission-rate", defaultRate);
        return fee.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }
}
