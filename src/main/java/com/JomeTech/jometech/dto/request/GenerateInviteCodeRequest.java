package com.JomeTech.jometech.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record GenerateInviteCodeRequest(
        @NotBlank(message = "staff email is required")
        @Email(message = "Invalid emaiAddress format")
        String targetEmailAddress
) {
}
