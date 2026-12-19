package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;

public record WorkshopFinancialSummaryResponse(
        BigDecimal totalActiveQuotedRevenue,
        BigDecimal totalMaterialCostsIssued,
        BigDecimal totalDirectJobExpenses,
        BigDecimal totalDisbursedProcurement,
        BigDecimal totalDisbursedPayroll,
        BigDecimal netCompanyProfit,
        long lowStockItemsCount,
        long pendingSuperAdminApprovalsCount
) {
}
