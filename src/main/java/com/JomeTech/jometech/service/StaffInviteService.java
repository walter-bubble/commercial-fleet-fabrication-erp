package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.response.StaffInviteResponse;
import com.JomeTech.jometech.enums.Role;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.StaffInviteCode;
import com.JomeTech.jometech.repository.StaffInviteCodeRepository;
import com.JomeTech.jometech.util.EmailRoleResolver;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
@Service
@RequiredArgsConstructor
public class StaffInviteService {
    private final StaffInviteCodeRepository inviteCodeRepository;
    private final EmailRoleResolver emailRoleResolver;
    private static final String CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional
    @Auditable(action = "GENERATE_STAFF_INVITE")
    public StaffInviteResponse generateInviteCode(String targetEmailAddress, AppUser superAdmin) {
        String normalizedEmail = targetEmailAddress.toLowerCase().trim();
        Role resolvedRole = emailRoleResolver.resolveRoleFromEmail(normalizedEmail);

        if (!emailRoleResolver.isStaffRole(resolvedRole)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STAFF_DOMAIN", "Invite codes can only be generated for internal corporate staff email domains");
        }

        String generatedCode;
        do {
            generatedCode = "INV-" + generateRandomString(6);
        } while (inviteCodeRepository.findByInviteCode(generatedCode).isPresent());

        StaffInviteCode invite = new StaffInviteCode();
        invite.setInviteCode(generatedCode);
        invite.setTargetEmailAddress(normalizedEmail);
        invite.setAssignedRole(resolvedRole);
        invite.setUsed(false);
        invite.setExpiresAt(Instant.now().plus(48, ChronoUnit.HOURS));
        invite.setCreatedBy(superAdmin);

        StaffInviteCode saved = inviteCodeRepository.saveAndFlush(invite);
        return mapToResponse(saved);
    }
    public StaffInviteResponse mapToResponse(StaffInviteCode i) {
        return new StaffInviteResponse(
                i.getId(),
                i.getInviteCode(),
                i.getTargetEmailAddress(),
                i.getAssignedRole(),
                i.isUsed(),
                i.getExpiresAt(),
                i.getCreatedAt()
        );
    }

    private String generateRandomString(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(CHARACTERS.charAt(RANDOM.nextInt(CHARACTERS.length())));
        }
        return sb.toString();
    }
}
