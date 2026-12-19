package com.JomeTech.jometech.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.List;

public record QuoteOrderRequest(
        @NotNull(message = "Total quoted amount is required")
        @Positive(message = "Quoted amount must be greater than zero")
        BigDecimal totalQuotedAmount,

        @NotEmpty(message = "At least one payment milestone is required")
        @Valid
        List<MilestonePlanItem> milestones
) {
}
