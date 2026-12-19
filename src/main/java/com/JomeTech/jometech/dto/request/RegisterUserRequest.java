package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterUserRequest(
        @NotBlank(message = "Full name is required")
        @Size(max=50)
        String fullName,

        @NotBlank(message = "emailAddress is required")
        @Size(max=150)
        String emailAddress,

        @NotBlank(message = "phone number is required")
        @Size(max = 15)
        String phoneNumber,

        @NotBlank(message = "National ID number is required")
        @Size(max=10)
        String nationalId,

        @NotBlank(message = "password is required")
        @Size(min=8,message = "password must be atleast 8 characters")
        String password,

        String inviteCode
) {
}
