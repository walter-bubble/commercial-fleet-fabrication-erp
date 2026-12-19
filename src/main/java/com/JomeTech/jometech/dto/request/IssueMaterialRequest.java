package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.UUID;

public record IssueMaterialRequest(
        UUID buildOrderId,
        UUID repairRequestId,

        @NotNull(message = "Inventory item ID is required")
        UUID inventoryItemId,

        @NotNull(message = "Quantity is required")
        @Positive(message = "Quantity must be greater than zero")
        BigDecimal quantityIssued,

        @NotNull(message = "Requesting Foreman ID is required")
        UUID requestedByForemanId
) {
}
