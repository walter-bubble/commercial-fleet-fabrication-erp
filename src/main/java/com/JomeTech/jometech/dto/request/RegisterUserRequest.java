package com.JomeTech.jometech.dto.request;

import com.walter.toolkit.security_starter.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterUserRequest(
        @NotBlank(message = "Full name is required")
        @Size(max=50)
        String fullName,

        @NotBlank(message = "emailAddress is required")
        @Email(message = "Invalid email format")
        @Size(max=150)
        String emailAddress,

        @NotBlank(message = "phone number is required")
        @Size(max = 15)
        String phoneNumber,

        @NotBlank(message = "National ID number is required")
        @Size(max=10)
        String nationalId,

        @NotBlank(message = "password is required")
       @StrongPassword
        String password,

        String inviteCode
) {
}
