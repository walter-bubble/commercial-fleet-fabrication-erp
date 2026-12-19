package com.JomeTech.jometech.service;

import com.JomeTech.jometech.model.AppUser;
import com.JomeTech.jometech.repository.AppUserRepository;
import com.walter.toolkit.security_starter.user.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final AppUserRepository appUserRepository;

    @Override
    public UserDetails loadUserByUsername(String emailAddress) throws UsernameNotFoundException {
        AppUser user = appUserRepository.findByEmailAddress(emailAddress.toLowerCase().trim())
                .orElseThrow(()->new UsernameNotFoundException("User not found with email: " + emailAddress));
        return new CustomUserDetails(user);
    }
}
