package com.paylink.support.adapter;

import com.paylink.accounts.persistence.LedgerEntryEntity;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.support.port.LedgerLine;
import com.paylink.support.port.LedgerLookupPort;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Reads ledger lines for a payment from the Accounts module. */
@Component
public class JpaLedgerLookupAdapter implements LedgerLookupPort {

    private final LedgerEntryRepository ledgerEntries;

    public JpaLedgerLookupAdapter(LedgerEntryRepository ledgerEntries) {
        this.ledgerEntries = ledgerEntries;
    }

    @Override
    public List<LedgerLine> entriesForPayment(UUID paymentId) {
        return ledgerEntries.findByPaymentIdOrderByCreatedAtAscIdAsc(paymentId).stream()
                .map(JpaLedgerLookupAdapter::toLine)
                .toList();
    }

    private static LedgerLine toLine(LedgerEntryEntity e) {
        return new LedgerLine(
                e.getCreatedAt(),
                e.getEntryType().name(),
                e.getDirection().name(),
                e.getBucket().name(),
                e.getAmount().toPlainString(),
                e.getReason());
    }
}
