package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ConfirmPayoutPaidRequest(
        @NotBlank(message = "M-Pesa receipt number is required")
        @Pattern(regexp = "^[A-Za-z0-9]{10}$", message = "Enter the 10-character M-Pesa receipt number")
        String mpesaReceiptNumber
) {
}
