package com.JomeTech.jometech.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ChassisModelResponse(
        UUID id,
        String manufacturer,
        String modelName,
        String tonnageCapacity,
        boolean active,
        Instant createdAt
) {
}
