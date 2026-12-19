package com.JomeTech.jometech.util;

import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.repository.AppUserRepository;
import com.walter.toolkit.security_starter.exception.ApiException;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CurrentUserProvider {
    private final AppUserRepository appUserRepository;

    public AppUser getCurrentUser(CustomUserDetails principal) {
        if (principal == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required");
        }
        return appUserRepository.findByEmailAddress(principal.getUsername())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "Authenticated user not found"));
    }
}
