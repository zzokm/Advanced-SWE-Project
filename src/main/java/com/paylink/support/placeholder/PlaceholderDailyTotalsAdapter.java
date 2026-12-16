package com.paylink.support.placeholder;

import com.paylink.support.port.DailyTotals;
import com.paylink.support.port.DailyTotalsPort;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER until the Payment and Accounts modules can total a day (Joy and Roaa). It reports
 * zero for everything. Delete this class when the real adapter exists.
 */
@Component
class PlaceholderDailyTotalsAdapter implements DailyTotalsPort {

    @Override
    public DailyTotals totalsFor(LocalDate day) {
        return new DailyTotals(day, 0, "0.00", "0.00", "0.00", List.of());
    }
}
