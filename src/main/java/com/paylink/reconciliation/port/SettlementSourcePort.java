package com.paylink.reconciliation.port;

import java.time.LocalDate;

/** Fetches a biller's settlement file for a day as CSV text (settlement-file-contract.md). */
public interface SettlementSourcePort {

    String fetch(String billerCode, LocalDate day);
}
