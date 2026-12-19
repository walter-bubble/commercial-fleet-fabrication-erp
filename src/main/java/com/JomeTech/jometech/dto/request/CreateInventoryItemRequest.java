package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CreateInventoryItemRequest(
        @NotBlank
        String itemCode,

        @NotBlank
        String name,

        @NotBlank
        String category,

        @NotBlank
        String unitOfMeasure,

        @NotNull
        @PositiveOrZero
        BigDecimal initialQuantity,

        @NotNull
        @PositiveOrZero
        BigDecimal reorderLevel,

        @NotNull
        @Positive
        BigDecimal unitCost
) {
}
