package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record PayrollBatchResponse(
        UUID id,
        String batchNumber,
        String periodLabel,
        LocalDate periodStart,
        LocalDate periodEnd,
        BigDecimal totalGrossAmount,
        BigDecimal totalDeductions,
        BigDecimal totalNetPayout,
        String status,
        String rejectionReason,
        String formulatedByAccountantName,
        String approvedBySuperAdminName,
        List<PayrollItemResponse> items,
        Instant createdAt,
        Instant approvedAt,
        Instant disbursedAt
) {
}
