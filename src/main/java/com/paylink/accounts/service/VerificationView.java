package com.paylink.accounts.service;

import java.util.UUID;

public record VerificationView(UUID requestId, UUID customerId, String status) {}
