package com.JomeTech.jometech.dto.response;

import com.JomeTech.jometech.enums.Role;

import java.time.Instant;
import java.util.UUID;

public record UserProfileResponse(
        UUID id,
        String fullName,
        String emailAddress,
        String phoneNumber,
        String nationalId,
        Role role,
        Instant createdAt
) {
}
