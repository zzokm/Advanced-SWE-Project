package com.paylink.support.placeholder;

import com.paylink.support.port.LedgerLine;
import com.paylink.support.port.LedgerLookupPort;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * PLACEHOLDER until the Accounts module can read ledger entries by payment id (Roaa). Delete this
 * class when the real adapter exists.
 */
@Component
class PlaceholderLedgerLookupAdapter implements LedgerLookupPort {

    @Override
    public List<LedgerLine> entriesForPayment(UUID paymentId) {
        return List.of();
    }
}
