package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.Size;

import java.util.UUID;

public record IntakeInspectionRequest(
        UUID buildOrderId,
        UUID repairRequestId,

        @Size(max = 30)
        String odometerReading,

        @Size(max = 30)
        String fuelLevel,

        @Size(max = 1000)
        String existingDamagesNotes,

        @Size(max = 500)
        String accessoriesInCab
) {
}
