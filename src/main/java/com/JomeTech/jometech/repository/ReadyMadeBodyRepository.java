package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.enums.ReadyMadeBodyStatus;
import com.JomeTech.jometech.model.ReadyMadeBody;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReadyMadeBodyRepository extends JpaRepository<ReadyMadeBody, UUID> {

    List<ReadyMadeBody> findByStatusOrderByCreatedAtDesc(ReadyMadeBodyStatus status);

    List<ReadyMadeBody>findAllByOrderByCreatedAtDesc();
}
