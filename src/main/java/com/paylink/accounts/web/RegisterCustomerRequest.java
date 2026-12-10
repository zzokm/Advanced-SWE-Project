package com.paylink.accounts.web;

import jakarta.validation.constraints.NotBlank;

public record RegisterCustomerRequest(@NotBlank String name, @NotBlank String phone, String email) {}
