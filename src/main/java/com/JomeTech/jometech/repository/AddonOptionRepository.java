package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.AddonOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AddonOptionRepository extends JpaRepository<AddonOption, UUID> {

    List<AddonOption>findByActiveTrue();

    boolean existsByNameIgnoreCase(String name);
}
