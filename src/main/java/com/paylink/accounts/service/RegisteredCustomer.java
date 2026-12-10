package com.paylink.accounts.service;

import java.util.UUID;

public record RegisteredCustomer(UUID customerId, UUID walletId, String verificationLevel) {}
