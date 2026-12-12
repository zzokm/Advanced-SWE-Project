package com.paylink.biller.catalog.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record ServiceAdminRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{2,50}") String serviceType,
        @NotNull @DecimalMin("0.01") BigDecimal minimumAmount,
        @NotNull @DecimalMin("0.01") BigDecimal maximumAmount,
        @NotNull List<@Valid InputFieldRequest> requiredInputFields) {

    public record InputFieldRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_]{0,99}") String fieldName,
            @NotBlank @Size(max = 255) String label,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{2,50}") String fieldType,
            boolean required,
            @Size(max = 500) String validationRegex) {}
}
