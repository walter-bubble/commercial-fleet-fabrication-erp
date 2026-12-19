package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.enums.PayrollStatus;
import com.JomeTech.jometech.model.PayrollBatch;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface PayrollBatchRepository extends JpaRepository<PayrollBatch, UUID> {

    boolean existsByBatchNumber(String batchNumber);

    List<PayrollBatch> findByStatusOrderByCreatedAtDesc(PayrollStatus status);

    List<PayrollBatch> findAllByOrderByCreatedAtDesc();
    Page<PayrollBatch> findAll(Pageable pageable);
    Page<PayrollBatch> findByStatus(PayrollStatus status, Pageable pageable);


    @Query("SELECT COALESCE(SUM(p.totalNetPayout), 0) FROM PayrollBatch p WHERE p.status = 'DISBURSED'")
    BigDecimal sumTotalDisbursedPayroll();
}
