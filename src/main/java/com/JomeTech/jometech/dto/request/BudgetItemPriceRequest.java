package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.UUID;

public record BudgetItemPriceRequest(
        @NotNull
        UUID requisitionItemId,

        @NotNull
        @Positive
        BigDecimal quotedUnitPrice
) {
}
