package com.paylink.accounts.service;

import com.paylink.accounts.api.TransactionView;
import com.paylink.accounts.persistence.LedgerEntryRepository;
import com.paylink.accounts.persistence.WalletRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read-only wallet history (FR-3). */
@Service
public class WalletHistoryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final WalletRepository wallets;
    private final LedgerEntryRepository ledger;

    public WalletHistoryService(WalletRepository wallets, LedgerEntryRepository ledger) {
        this.wallets = wallets;
        this.ledger = ledger;
    }

    @Transactional(readOnly = true)
    public List<TransactionView> history(UUID walletId, int page, int size) {
        if (!wallets.existsById(walletId)) {
            throw new WalletNotFoundException(walletId);
        }
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return ledger.findHistory(walletId, PageRequest.of(safePage, safeSize)).stream()
                .map(
                        e ->
                                new TransactionView(
                                        e.getId(),
                                        e.getEntryType().name(),
                                        e.getDirection().name(),
                                        e.getAmount(),
                                        e.getPaymentId(),
                                        e.getReason(),
                                        e.getCorrelationId(),
                                        e.getCreatedAt()))
                .toList();
    }
}
