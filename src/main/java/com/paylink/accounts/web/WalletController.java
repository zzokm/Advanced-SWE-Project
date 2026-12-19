package com.paylink.accounts.web;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.accounts.service.TopUpService;
import com.paylink.accounts.service.WalletHistoryService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    private static final String CURRENCY = "EGP";

    private final WalletOperations wallet;
    private final WalletHistoryService history;
    private final TopUpService topUps;

    public WalletController(
            WalletOperations wallet, WalletHistoryService history, TopUpService topUps) {
        this.wallet = wallet;
        this.history = history;
        this.topUps = topUps;
    }

    @GetMapping("/{walletId}/balance")
    public BalanceResponse balance(@PathVariable UUID walletId) {
        return toResponse(walletId, wallet.getBalances(walletId));
    }

    @GetMapping("/{walletId}/transactions")
    public List<TransactionResponse> transactions(
            @PathVariable UUID walletId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return history.history(walletId, page, size).stream()
                .map(
                        t ->
                                new TransactionResponse(
                                        t.id(),
                                        t.type(),
                                        t.direction(),
                                        t.amount(),
                                        t.paymentId(),
                                        t.reason(),
                                        t.reference(),
                                        t.createdAt()))
                .toList();
    }

    /** Idempotent: repeating the same reference credits the wallet only once. */
    @PostMapping("/{walletId}/top-ups")
    public BalanceResponse topUp(
            @PathVariable UUID walletId, @Valid @RequestBody TopUpRequest request) {
        Balances balances =
                topUps.topUp(
                        walletId,
                        request.amount(),
                        request.method(),
                        request.reference(),
                        request.cardToken(),
                        request.agentTerminalId());
        return toResponse(walletId, balances);
    }

    private BalanceResponse toResponse(UUID walletId, Balances balances) {
        return new BalanceResponse(walletId, CURRENCY, balances.available(), balances.held());
    }
}
