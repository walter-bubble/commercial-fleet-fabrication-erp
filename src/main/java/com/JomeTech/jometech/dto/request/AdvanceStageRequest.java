package com.JomeTech.jometech.dto.request;

import com.JomeTech.jometech.enums.FabricationStage;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdvanceStageRequest(
        @NotNull(message = "Next fabrication stage is required")
        FabricationStage nextStage,

        @Size(max = 500)
        String foremanNotes
) {
}
