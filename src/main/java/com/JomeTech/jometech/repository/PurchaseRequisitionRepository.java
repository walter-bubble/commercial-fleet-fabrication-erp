package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.enums.RequisitionStatus;
import com.JomeTech.jometech.model.PurchaseRequisition;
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

public interface PurchaseRequisitionRepository extends JpaRepository<PurchaseRequisition, UUID> {

    boolean existsByRequisitionNumber(String requisitionNumber);

    List<PurchaseRequisition> findByStatusOrderByCreatedAtDesc(RequisitionStatus status);

    List<PurchaseRequisition> findAllByOrderByCreatedAtDesc();

    Page<PurchaseRequisition> findAll(Pageable pageable);
    Page<PurchaseRequisition> findByStatus(RequisitionStatus status, Pageable pageable);

    Optional<PurchaseRequisition> findByDisbursementReference(String disbursementReference);

    @Query("SELECT COALESCE(SUM(p.totalBudgetAmount), 0) FROM PurchaseRequisition p WHERE p.status IN ('DISBURSED', 'RECEIVED_IN_STOCK')")
    BigDecimal sumTotalDisbursedProcurement();

    Optional<PurchaseRequisition> findByRequisitionNumber(String requisitionNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PurchaseRequisition r WHERE r.id = :id")
    Optional<PurchaseRequisition> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT r FROM PurchaseRequisition r WHERE r.disbursementReference = :ref OR CONCAT(',', COALESCE(r.attemptedReferences, ''), ',') LIKE CONCAT('%,', :ref, ',%')")
    Optional<PurchaseRequisition> findByAnyAttemptedReference(@Param("ref") String ref);

}
