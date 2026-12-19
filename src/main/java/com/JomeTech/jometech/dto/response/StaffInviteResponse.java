package com.JomeTech.jometech.dto.response;

import com.JomeTech.jometech.enums.Role;

import java.time.Instant;
import java.util.UUID;

public record StaffInviteResponse(
        UUID id,
        String code,
        String targetEmailAddress,
        Role assignedRole,
        boolean used,
        Instant expireAt,
        Instant createdAt
) {
}
