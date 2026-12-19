package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MaterialIssueResponse(
        UUID id,
        UUID buildOrderId,
        UUID repairRequestId,
        String jobReferenceNumber,
        String itemName,
        String unitOfMeasure,
        BigDecimal quantityIssued,
        BigDecimal unitCostAtIssue,
        BigDecimal totalCost,
        String requestedByForemanName,
        String issuedByStoresName,
        Instant issuedAt
) {
}
