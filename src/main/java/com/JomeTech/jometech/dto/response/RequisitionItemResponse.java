package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record RequisitionItemResponse(
        UUID id,
        UUID inventoryItemId,
        String itemName,
        String unitOfMeasure,
        BigDecimal requestedQuantity,
        BigDecimal quotedUnitPrice,
        BigDecimal lineTotal
) {
}
