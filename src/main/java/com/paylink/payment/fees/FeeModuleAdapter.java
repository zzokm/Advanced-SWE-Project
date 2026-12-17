package com.paylink.payment.fees;

import com.paylink.fees.api.ServiceCategory;
import com.paylink.payment.port.FeeCalculationPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Lets the payment module use the real fee rules (FR-16). */
@Component
public class FeeModuleAdapter implements FeeCalculationPort {

    private final com.paylink.fees.api.FeeCalculationPort fees;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public FeeModuleAdapter(
            com.paylink.fees.api.FeeCalculationPort fees, JdbcTemplate jdbc, Clock clock) {
        this.fees = fees;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public BigDecimal calculateFee(UUID billerId, UUID serviceId, BigDecimal amount) {
        return jdbc.queryForObject(
                "select b.code, s.service_type from services s "
                        + "join billers b on b.id = s.biller_id where s.id = ? and b.id = ?",
                (rs, row) ->
                        fees.calculate(
                                        ServiceCategory.valueOf(rs.getString("service_type")),
                                        rs.getString("code"),
                                        amount,
                                        LocalDate.now(clock))
                                .fee(),
                serviceId,
                billerId);
    }
}
