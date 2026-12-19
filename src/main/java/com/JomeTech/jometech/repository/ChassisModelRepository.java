package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.ChassisModel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChassisModelRepository extends JpaRepository<ChassisModel, UUID> {

    List<ChassisModel>findByActiveTrueOrderByCreatedAtAsc();

    boolean existsByModelNameIgnoreCase(String name);
}
