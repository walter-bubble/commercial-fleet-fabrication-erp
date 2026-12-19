package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record EnrollEmployeePayrollRequest(
        @NotNull(message = "Base payment is required")
        @Positive(message = "Pay rate must be greater than 0")
        BigDecimal basePayRate
) {
}
