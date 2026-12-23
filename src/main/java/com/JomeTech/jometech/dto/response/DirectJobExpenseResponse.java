package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DirectJobExpenseResponse(
        UUID id,
        UUID buildOrderId,
        UUID repairRequestId,
        String jobReferenceNumber,
        String description,
        BigDecimal amount,
        String receiptUrl,
        String status,
        String recordedByAccountantName,
        String approvedBySuperAdminName,
        Instant createdAt
) {
}
