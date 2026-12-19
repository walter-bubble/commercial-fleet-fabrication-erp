package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record VerifyEftPaymentRequest(
        @NotNull(message = "Approval decision is required")
        Boolean approved,

        @NotBlank(message = "Bank transaction reference is required")
        String bankReference,

        BigDecimal verifiedAmount
) {
}
