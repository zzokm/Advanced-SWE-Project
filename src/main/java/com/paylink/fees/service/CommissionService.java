package com.paylink.fees.service;

import com.paylink.fees.api.CommissionPort;
import com.paylink.fees.config.FeeProperties;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;

@Service
public class CommissionService implements CommissionPort {

    private final BigDecimal rate;

    public CommissionService(FeeProperties properties) {
        this.rate = properties.commissionRate();
    }

    @Override
    public BigDecimal commissionOn(BigDecimal fee) {
        return fee.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }
}
