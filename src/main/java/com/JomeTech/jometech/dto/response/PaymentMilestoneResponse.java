package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentMilestoneResponse(
        UUID id,
        UUID buildOrderId,
        UUID repairRequestId,
        String jobReferenceNumber,
        String milestoneName,
        Integer percentage,
        BigDecimal amountDue,
        BigDecimal amountPaid,
        String paymentMethod,
        String paymentStatus,
        String transactionReference,
        String eftSlipUrl,
        Instant paidAt,
        Instant createdAt
) {
}
