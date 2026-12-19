package com.paylink.accounts.api;

import java.math.BigDecimal;
import java.util.UUID;

public record WalletTopUpRecorded(UUID ledgerEntryId, UUID customerId, String reference, BigDecimal amount) {}
