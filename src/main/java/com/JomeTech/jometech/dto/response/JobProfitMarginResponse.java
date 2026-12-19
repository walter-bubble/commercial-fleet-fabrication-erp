package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record JobProfitMarginResponse(
        UUID jobId,
        String jobReferenceNumber,
        String jobType,
        String clientName,
        String vehicleDetails,
        BigDecimal quotedRevenue,
        BigDecimal totalCollectedToDate,
        BigDecimal totalMaterialCost,
        BigDecimal totalDirectExpenses,
        BigDecimal totalJobCost,
        BigDecimal grossProfit,
        BigDecimal profitMarginPercentage,
        boolean lowMarginAlert
) {
}
