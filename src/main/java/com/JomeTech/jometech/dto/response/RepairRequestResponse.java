package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RepairRequestResponse(
        UUID id,
        String repairNumber,
        UUID clientId,
        String clientName,
        String vehicleModel,
        String registrationNumber,
        String chassisNumber,
        List<String> repairCategories,
        String problemDescription,
        List<String> damagePhotoUrls,
        BigDecimal quotedAmount,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
}
