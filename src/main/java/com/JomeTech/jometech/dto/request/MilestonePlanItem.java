package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record MilestonePlanItem(
        @NotBlank(message = "Milestone name is required")
        String milestoneName,

        @NotNull(message = "Milestone percentage is required")
        @Min(value = 1, message = "Percentage must be at least 1%")
        @Max(value = 100, message = "Percentage cannot exceed 100%")
        Integer percentage
) {
}
