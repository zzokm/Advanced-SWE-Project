package com.paylink.accounts.api;

import java.math.BigDecimal;

/** Wallet balances in EGP. Always computed from ledger entries, never stored. */
public record Balances(BigDecimal available, BigDecimal held) {}
