package com.paylink.accounts.web;

import jakarta.validation.constraints.NotBlank;

public record SubmitVerificationRequest(@NotBlank String documentRef) {}
