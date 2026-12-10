package com.paylink.accounts.service;

import java.util.UUID;

public class WalletNotFoundException extends IllegalArgumentException {

    public WalletNotFoundException(UUID walletId) {
        super("Wallet not found: " + walletId);
    }
}
