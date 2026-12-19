package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record InventoryItemResponse(
        UUID id,
        String itemCode,
        String name,
        String category,
        String unitOfMeasure,
        BigDecimal quantityInStock,
        BigDecimal reorderLevel,
        BigDecimal unitCost,
        boolean lowStock,
        Instant updatedAt
) {
}
