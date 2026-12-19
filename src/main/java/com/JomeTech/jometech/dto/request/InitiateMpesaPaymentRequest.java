package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record InitiateMpesaPaymentRequest(
        @NotNull(message = "Payment milestone ID is required")
        UUID milestoneId,

        @NotBlank(message = "M-Pesa phone number is required")
        String mpesaPhoneNumber
) {
}
