package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.IntakeInspection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IntakeInspectionRepository extends JpaRepository<IntakeInspection, UUID> {

    Optional<IntakeInspection>findByBuildOrderId(UUID buildOrder);

    Optional<IntakeInspection>findByRepairRequestId(UUID repairRequestId);
}
