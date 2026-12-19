package com.JomeTech.jometech.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public record CreatePayrollBatchRequest(
        @NotBlank(message = "Period label is required")
        String periodLabel,

        @NotNull(message = "Period start date is required")
        LocalDate periodStart,

        @NotNull(message = "Period end date is required")
        LocalDate periodEnd,

        @NotEmpty(message = "Payroll batch must contain at least one worker")
        @Valid
        List<PayrollItemInput> items
) {
}
