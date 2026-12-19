package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.enums.Role;
import com.JomeTech.jometech.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmailAddress(String emailAddress);

    boolean existsByEmailAddress(String emailAddress);

    boolean existsByPhoneNumber(String phoneNumber);

    boolean existsByNationalId(String nationalId);

    long countByRole(Role role);

    List<AppUser>findByRole(Role role);
}
