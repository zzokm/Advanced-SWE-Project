package com.paylink.biller.catalog.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateBillerRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{2,50}") String code,
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{2,50}") String protocol) {}
