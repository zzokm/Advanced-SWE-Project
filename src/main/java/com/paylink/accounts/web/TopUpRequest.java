package com.paylink.accounts.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record TopUpRequest(
        @NotNull BigDecimal amount,
        @NotBlank String method,
        @NotBlank String reference,
        String cardToken,
        String agentTerminalId) {}
