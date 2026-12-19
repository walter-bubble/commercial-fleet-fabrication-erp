package com.JomeTech.jometech.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BodyTypeResponse(
        UUID id,
        String name,
        String description,
        BigDecimal basePrice,
        List<String> samplePhotoUrls,
        boolean active,
        Instant createdAt
) {
}
