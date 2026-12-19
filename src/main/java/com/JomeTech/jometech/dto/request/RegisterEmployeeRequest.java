package com.JomeTech.jometech.dto.request;

import com.JomeTech.jometech.enums.EmploymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterEmployeeRequest(

        @NotBlank(message = "full name is required")
        @Size(max = 50)
        String fullName,

        @NotBlank(message = "phone number is required")
        @Size(max = 15)
        String phoneNumber,

        @NotBlank(message = "National ID is required")
        @Size(max = 9)
        String nationalId,

        @NotBlank(message = "job title is required")
        @Size(max = 50)
        String jobTitle,

        @NotNull(message = "Employment type is required")
        EmploymentType employmentType
) {
}
