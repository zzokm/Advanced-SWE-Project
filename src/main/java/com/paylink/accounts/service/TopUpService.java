package com.paylink.accounts.service;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.WalletOperations;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Wallet top-up (FR-4). The card is simulated: the token DECLINED is refused, anything else is
 * approved. Agent cash needs the terminal id of the Agent who confirmed receiving the cash.
 */
@Service
public class TopUpService {

    static final String DECLINED_TOKEN = "DECLINED";

    private final WalletOperations wallet;

    public TopUpService(WalletOperations wallet) {
        this.wallet = wallet;
    }

    public Balances topUp(
            UUID walletId,
            BigDecimal amount,
            String method,
            String reference,
            String cardToken,
            String agentTerminalId) {
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("A top-up reference is required");
        }
        switch (parseMethod(method)) {
            case CARD -> {
                if (cardToken == null || cardToken.isBlank()) {
                    throw new IllegalArgumentException("A card token is required");
                }
                if (DECLINED_TOKEN.equals(cardToken)) {
                    throw new TopUpDeclinedException();
                }
            }
            case AGENT_CASH -> {
                if (agentTerminalId == null || agentTerminalId.isBlank()) {
                    throw new IllegalArgumentException(
                            "The Agent must confirm receiving the cash (agentTerminalId)");
                }
            }
        }
        try {
            wallet.credit(walletId, amount, "TOP_UP", reference.trim());
        } catch (IllegalStateException e) {
            // Same reference already credited a different amount: a client conflict, not a 500.
            throw new TopUpConflictException(e.getMessage());
        }
        return wallet.getBalances(walletId);
    }

    private TopUpMethod parseMethod(String method) {
        try {
            return TopUpMethod.valueOf(method);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalArgumentException("Method must be CARD or AGENT_CASH");
        }
    }

    enum TopUpMethod {
        CARD,
        AGENT_CASH
    }
}
