package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.UUID;

public record PayrollItemInput(
        @NotNull
        UUID employeeId,

        Integer daysWorked,

        @NotNull
        @PositiveOrZero
        BigDecimal allowancesOrOvertime,

        @NotNull
        @PositiveOrZero
        BigDecimal deductions
) {
}
