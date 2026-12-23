package com.JomeTech.jometech.service;

import com.JomeTech.jometech.dto.request.RegisterUserRequest;
import com.JomeTech.jometech.dto.response.UserProfileResponse;
import com.JomeTech.jometech.enums.Role;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.model.StaffInviteCode;
import com.JomeTech.jometech.repository.AppUserRepository;
import com.JomeTech.jometech.repository.StaffInviteCodeRepository;
import com.JomeTech.jometech.util.EmailRoleResolver;
import com.walter.toolkit.security_starter.audit.Auditable;
import com.walter.toolkit.security_starter.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class RegistrationService {

    private final AppUserRepository appUserRepository;
    private final EmailRoleResolver emailRoleResolver;
    private final StaffInviteCodeRepository inviteCodeRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.bootstrap-code}")
    private String bootStrapAdminCode;

    @Transactional
    @Auditable(action = "REGISTER_USER")
    public UserProfileResponse registerUser(RegisterUserRequest request) {
        String normalizedEmail = request.emailAddress().toLowerCase().trim();

        if (appUserRepository.existsByEmailAddress(normalizedEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS","EmailAddress is already registered");
        }
        if (appUserRepository.existsByPhoneNumber(request.phoneNumber().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "PHONE_NUMBER_EXISTS","Phone number is already registered");
        }
        if (appUserRepository.existsByNationalId(request.nationalId().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "NATIONAL_ID_EXISTS","National Id already registered");
        }

        Role assignedRole = emailRoleResolver.resolveRoleFromEmail(normalizedEmail);
        if (emailRoleResolver.isStaffRole(assignedRole)) {
            validateStaffAuthorization(normalizedEmail, assignedRole, request.inviteCode());
        }

        AppUser user = new AppUser();
        user.setFullName(request.fullName().trim());
        user.setEmailAddress(normalizedEmail);
        user.setPhoneNumber(request.phoneNumber().trim());
        user.setNationalId(request.nationalId().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(assignedRole);

        AppUser saved = appUserRepository.saveAndFlush(user);
        return new UserProfileResponse(
                saved.getId(),
                saved.getFullName(),
                saved.getEmailAddress(),
                saved.getPhoneNumber(),
                saved.getNationalId(),
                saved.getRole(),
                saved.getCreatedAt()
        );
    }

    private void validateStaffAuthorization(String emailAddress, Role role, String providedCode) {
        if (providedCode == null || providedCode.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVITE_CODE_REQUIRED", "Staff invite code is required for internal staff emails");
        }
        if (role == Role.SUPER_ADMIN && appUserRepository.countByRole(Role.SUPER_ADMIN) == 0) {
            if (bootStrapAdminCode == null || bootStrapAdminCode.isBlank() || !bootStrapAdminCode.equals(providedCode.trim())){
            throw new ApiException(HttpStatus.FORBIDDEN, "INVALID_BOOTSTRAP_CODE", "Invalid bootstrap code for initial Super Admin setup");
        }
        return;
    }

        StaffInviteCode invite = inviteCodeRepository.findByInviteCode(providedCode.trim().toUpperCase())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "INVALID_INVITE_CODE", "Invalid staff invite code"));
        if (invite.isUsed()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVITE_ALREADY_USED", "This invite code has already been used");
        }
        if (!invite.getTargetEmailAddress().equalsIgnoreCase(emailAddress)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_MISMATCH", "This invite code was issued for a different email");
        }
        if (Instant.now().isAfter(invite.getExpiresAt())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVITE_EXPIRED", "This invite code has expired");
        }
        invite.setUsed(true);
        inviteCodeRepository.saveAndFlush(invite);
    }
}

