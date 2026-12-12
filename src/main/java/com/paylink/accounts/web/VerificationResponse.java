package com.paylink.accounts.web;

import java.util.UUID;

public record VerificationResponse(UUID requestId, UUID customerId, String status) {}
