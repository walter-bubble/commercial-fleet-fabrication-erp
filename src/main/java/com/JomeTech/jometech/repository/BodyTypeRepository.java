package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.BodyType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BodyTypeRepository extends JpaRepository<BodyType, UUID> {

    List<BodyType>findByActiveTrueOrderByCreatedAtAsc();

    boolean existsByNameIgnoreCase(String name);
}
