package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateAddonRequest(
        @NotBlank(message = "Add-on name is required")
        @Size(max = 80)
        String name,

        @Size(max = 300)
        String description,

        @NotNull(message = "Unit price is required")
        @Positive(message = "Unit price must be greater than zero")
        BigDecimal unitPrice
) {
}
