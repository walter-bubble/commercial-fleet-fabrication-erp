package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BuildOrderResponse(
        UUID id,
        String orderNumber,
        UUID clientId,
        String clientName,
        String orderType,
        String vehicleModelName,
        String registrationNumber,
        String chassisNumber,
        String bodyTypeName,
        UUID readyMadeBodyId,
        String dimensions,
        String steelGauge,
        String bodyColor,
        String cabinColor,
        String axleConfiguration,
        String axleConfigurationNotes,
        BigDecimal totalQuotedAmount,
        String status,
        String currentStage,
        List<OrderAddonResponse> addons,
        Instant createdAt,
        Instant updatedAt
) {
}
