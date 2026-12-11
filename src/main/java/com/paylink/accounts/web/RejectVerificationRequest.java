package com.paylink.accounts.web;

import jakarta.validation.constraints.NotBlank;

public record RejectVerificationRequest(@NotBlank String reason) {}
