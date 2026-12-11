package com.paylink.accounts.service;

import java.util.UUID;

public record CustomerView(
        UUID id, String name, String phone, String email, String verificationLevel, UUID walletId) {}
