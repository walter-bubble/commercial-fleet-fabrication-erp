package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateReadyMadeBodyRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 100)
        String title,

        @NotNull(message = "Body type ID is required")
        UUID bodyTypeId,

        @NotBlank(message = "Compatible chassis description is required")
        @Size(max = 150)
        String compatibleChassis,

        @NotBlank(message = "Dimensions are required")
        @Size(max = 80)
        String dimensions,

        @Size(max = 30)
        String steelGauge,

        @Size(max = 40)
        String currentColor,

        @NotNull(message = "Price is required")
        @Positive(message = "Price must be greater than zero")
        BigDecimal price
) {
}
