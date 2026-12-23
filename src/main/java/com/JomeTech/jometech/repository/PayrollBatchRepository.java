package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.enums.PayrollStatus;
import com.JomeTech.jometech.model.PayrollBatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollBatchRepository extends JpaRepository<PayrollBatch, UUID> {

    boolean existsByBatchNumber(String batchNumber);

    List<PayrollBatch> findByStatusOrderByCreatedAtDesc(PayrollStatus status);

    Page<PayrollBatch> findAll(Pageable pageable);
    Page<PayrollBatch> findByStatus(PayrollStatus status, Pageable pageable);


    @Query("SELECT COALESCE(SUM(p.totalNetPayout), 0) FROM PayrollBatch p WHERE p.status = 'DISBURSED'")
    BigDecimal sumTotalDisbursedPayroll();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM PayrollBatch b WHERE b.id = :id")
    Optional<PayrollBatch> findByIdForUpdate(@Param("id") UUID id);
}
