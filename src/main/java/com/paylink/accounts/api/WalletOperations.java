package com.paylink.accounts.api;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Public interface of the Accounts and Wallet module (FR-3, FR-5, FR-12).
 *
 * <p>Rules: amounts are BigDecimal in EGP with two decimals; every operation writes ledger
 * entries and never edits a balance; repeating an operation with the same reference has no
 * further effect (idempotent).
 */
public interface WalletOperations {

    /** Available and held balance of a wallet, computed from its ledger entries. */
    Balances getBalances(UUID walletId);

    /**
     * Adds money to the available balance (top-up, refund, agent commission). A second call with
     * the same correlationId and type does nothing.
     */
    void credit(UUID walletId, BigDecimal amount, String entryType, String correlationId);

    /**
     * Moves money from available to held for a payment. Returns INSUFFICIENT_FUNDS instead of
     * letting the balance go negative, even when two payments arrive at the same moment (hard case
     * #4). A second call for the same paymentId returns HELD without moving money again.
     */
    HoldResult hold(UUID walletId, UUID paymentId, BigDecimal amount);

    /** The payment failed: moves the held money back to available. */
    void release(UUID paymentId);

    /** The payment completed: turns the held money into a final charge. */
    void charge(UUID paymentId);
}
