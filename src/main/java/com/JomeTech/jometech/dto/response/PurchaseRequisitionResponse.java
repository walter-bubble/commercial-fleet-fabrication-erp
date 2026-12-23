package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PurchaseRequisitionResponse(
        UUID id,
        String requisitionNumber,
        String supplierName,
        String supplierPhoneOrPaybill,
        BigDecimal totalBudgetAmount,
        String status,
        String disbursementMethod,
        String disbursementReference,
        String rejectionReason,
        String requestedByStoresName,
        String budgetedByAccountantName,
        String approvedBySuperAdminName,
        List<RequisitionItemResponse> items,
        Instant createdAt,
        Instant approvedAt,
        Instant disbursedAt,
        String failureReason
) {
}
