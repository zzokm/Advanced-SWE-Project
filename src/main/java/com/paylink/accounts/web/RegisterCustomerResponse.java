package com.paylink.accounts.web;

import java.util.UUID;

public record RegisterCustomerResponse(UUID customerId, UUID walletId, String verificationLevel) {}
