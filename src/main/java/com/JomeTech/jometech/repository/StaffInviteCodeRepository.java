package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.StaffInviteCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffInviteCodeRepository extends JpaRepository<StaffInviteCode, UUID> {

    Optional<StaffInviteCode> findByInviteCode(String code);

    List<StaffInviteCode> findAllByOrderByCreatedAtDesc();
}
