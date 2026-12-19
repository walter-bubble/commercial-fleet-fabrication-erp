package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.BuildMilestone;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BuildMilestoneRepository extends JpaRepository<BuildMilestone, UUID> {
    List<BuildMilestone>findByBuildOrderIdOrderByCompletedAtAsc(UUID buildOrderId);
}
