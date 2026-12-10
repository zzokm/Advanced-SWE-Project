package com.paylink.accounts.web;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.util.UUID;

/** Balances are sent as decimal strings such as "147.50". */
public record BalanceResponse(
        UUID walletId,
        String currency,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal available,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal held) {}
