package com.paylink.accounts.adapter;

import com.paylink.accounts.persistence.LedgerEntryEntity;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.support.port.LedgerLine;
import com.paylink.support.port.LedgerLookupPort;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Read-only ledger history for one payment (FR-20). Owner: Accounts and Wallet (Roaa). */
@Component
@Primary
public class LedgerLookupAdapter implements LedgerLookupPort {

    private final LedgerEntryRepository entries;

    public LedgerLookupAdapter(LedgerEntryRepository entries) {
        this.entries = entries;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerLine> entriesForPayment(UUID paymentId) {
        return entries.findByPaymentIdOrderByCreatedAtAsc(paymentId).stream()
                .map(this::toLine)
                .toList();
    }

    private LedgerLine toLine(LedgerEntryEntity entry) {
        String amount = entry.getAmount().setScale(2, RoundingMode.UNNECESSARY).toPlainString();
        return new LedgerLine(
                entry.getCreatedAt(),
                entry.getEntryType().name(),
                entry.getDirection().name(),
                entry.getBucket().name(),
                amount,
                entry.getReason());
    }
}
