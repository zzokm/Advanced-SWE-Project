package com.paylink.accounts.web;

import java.util.UUID;

public record CustomerResponse(
        UUID id, String name, String phone, String email, String verificationLevel, UUID walletId) {}
