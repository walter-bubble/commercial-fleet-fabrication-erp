package com.JomeTech.jometech.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BuildMilestoneResponse(
        UUID id,
        UUID buildOrderId,
        String stage,
        String foremanNotes,
        List<String> progressPhotoUrls,
        String updatedByName,
        Instant completedAt
) {
}
