package com.JomeTech.jometech.controller;

import com.JomeTech.jometech.dto.request.GenerateInviteCodeRequest;
import com.JomeTech.jometech.dto.request.RegisterUserRequest;
import com.JomeTech.jometech.dto.response.StaffInviteResponse;
import com.JomeTech.jometech.dto.response.UserProfileResponse;
import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.repository.StaffInviteCodeRepository;
import com.JomeTech.jometech.service.RegistrationService;
import com.JomeTech.jometech.service.StaffInviteService;
import com.JomeTech.jometech.util.CurrentUserProvider;
import com.walter.toolkit.security_starter.response.ApiResponse;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthRegistrationController {

    private final RegistrationService registrationService;
    private final StaffInviteService staffInviteService;
    private final StaffInviteCodeRepository inviteCodeRepository;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserProfileResponse>> register(@Valid @RequestBody RegisterUserRequest request) {
        UserProfileResponse response = registrationService.registerUser(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Account registered successfully", response));
    }
    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserProfileResponse>> getCurrentUserProfile(
            @AuthenticationPrincipal CustomUserDetails principal) {

        AppUser user = currentUserProvider.getCurrentUser(principal);
        UserProfileResponse profile = new UserProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmailAddress(),
                user.getPhoneNumber(),
                user.getNationalId(),
                user.getRole(),
                user.getCreatedAt()
        );
        return ResponseEntity.ok(ApiResponse.success("Authenticated user profile retrieved", profile));
    }

    @PostMapping("/invites")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<StaffInviteResponse>> generateStaffInvite(@Valid @RequestBody GenerateInviteCodeRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
        AppUser superAdmin = currentUserProvider.getCurrentUser(principal);
        StaffInviteResponse response = staffInviteService.generateInviteCode(request.targetEmailAddress(), superAdmin);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Staff invite code generated", response));
    }

    @GetMapping("/invites")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<StaffInviteResponse>>> getAllInvites() {
        List<StaffInviteResponse> invites = inviteCodeRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(staffInviteService::mapToResponse)
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Staff invites retrieved", invites));
    }
}
