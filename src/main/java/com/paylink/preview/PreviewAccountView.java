package com.paylink.preview;

import java.time.Instant;
import java.util.UUID;

public record PreviewAccountView(
        UUID customerId,
        UUID walletId,
        String verificationLevel,
        String name,
        String phone,
        String email,
        Instant seededAt,
        boolean preview) {}
