package com.JomeTech.jometech.dto.response;

import com.JomeTech.jometech.enums.EmploymentType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record EmployeeResponse(
        UUID id,
        String fullName,
        String nationalId,
        String phoneNumber,
        String jobTitle,
        EmploymentType employmentType,
        BigDecimal basePayRate,
        boolean verifiedByForeman,
        boolean enrolledInPayroll,
        boolean active,
        Instant createdAt
) {
}
