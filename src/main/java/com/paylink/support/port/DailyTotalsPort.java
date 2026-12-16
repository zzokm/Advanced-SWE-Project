package com.paylink.support.port;

import java.time.LocalDate;

/** Totals of an Africa/Cairo calendar day. Provided by the Payment and Accounts modules. */
public interface DailyTotalsPort {

    DailyTotals totalsFor(LocalDate day);
}
