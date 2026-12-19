package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotNull;

public record AdminApprovalRequest(
        @NotNull(message = "Approval decision is required")
        Boolean approved,

        String rejectionReason
) {
}
