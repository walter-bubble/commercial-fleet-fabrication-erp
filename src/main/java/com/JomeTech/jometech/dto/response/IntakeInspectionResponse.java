package com.JomeTech.jometech.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record IntakeInspectionResponse(
        UUID id,
        UUID buildOrderId,
        UUID repairRequestId,
        String odometerReading,
        String fuelLevel,
        String existingDamagesNotes,
        String accessoriesInCab,
        List<String> intakePhotoUrls,
        String inspectedByName,
        Instant inspectedAt
) {
}
