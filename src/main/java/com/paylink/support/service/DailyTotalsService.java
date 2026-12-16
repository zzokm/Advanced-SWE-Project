package com.paylink.support.service;

import com.paylink.support.port.DailyTotals;
import com.paylink.support.port.DailyTotalsPort;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Service;

/** Daily totals for the admin (FR-28). Without a date it shows today in Africa/Cairo. */
@Service
public class DailyTotalsService {

    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private final DailyTotalsPort totals;

    public DailyTotalsService(DailyTotalsPort totals) {
        this.totals = totals;
    }

    public DailyTotals totalsFor(LocalDate day) {
        return totals.totalsFor(day == null ? LocalDate.now(CAIRO) : day);
    }
}
