package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReadyMadeBodyResponse(
        UUID id,
        String title,
        UUID bodyTypeId,
        String bodyTypeName,
        String compatibleChassis,
        String dimensions,
        String steelGauge,
        String currentColor,
        BigDecimal price,
        String status,
        List<String> photoUrls,
        Instant createdAt
) {
}
