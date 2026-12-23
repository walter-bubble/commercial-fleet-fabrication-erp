package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MarkPayoutFailedRequest(
        @NotBlank(message = "A reason is required")
        @Size(min = 10, max = 500, message = "Reason must be 10 to 500 characters")
        String reason,

        @NotNull(message = "Confirmation is required")
        @AssertTrue(message = "You must confirm you checked the M-Pesa portal and no payment was made")
        Boolean confirmedNotPaidInMpesa
) {
}
