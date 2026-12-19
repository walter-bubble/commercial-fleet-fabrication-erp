package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateBodyTypeRequest(

        @NotBlank(message = "Body type is required")
        @Size(max = 50)
        String name,

        @Size(max = 500)
        String description,

        @NotNull(message = "Base price is required")
        @Positive(message = "The base price must be greater than zero")
        BigDecimal basePrice
) {
}
