package com.paylink.payment.port;

import java.math.BigDecimal;
import java.util.UUID;

/** Fee calculation contract (implemented by Fees & Commissions module). */
public interface FeeCalculationPort {

    BigDecimal calculateFee(UUID billerId, UUID serviceId, BigDecimal billAmount);
}
