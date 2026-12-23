package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PayrollItemResponse(
        UUID id,
        UUID employeeId,
        String employeeName,
        String nationalId,
        String phoneNumber,
        String jobTitle,
        Integer daysWorked,
        BigDecimal grossPay,
        BigDecimal allowancesOrOvertime,
        BigDecimal deductions,
        BigDecimal netPay,
        String payoutStatus,
        String mpesaTransactionRef,
        String failureReason,
        Instant processingStartedAt
) {
}
