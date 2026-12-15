package com.paylink.support.port;

import java.util.List;
import java.util.UUID;

/** Reads the ledger entries of a payment. Provided by the Accounts module. Read-only. */
public interface LedgerLookupPort {

    List<LedgerLine> entriesForPayment(UUID paymentId);
}
