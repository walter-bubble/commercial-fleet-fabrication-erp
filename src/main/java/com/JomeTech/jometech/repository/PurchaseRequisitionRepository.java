package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.enums.RequisitionStatus;
import com.JomeTech.jometech.model.PurchaseRequisition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface PurchaseRequisitionRepository extends JpaRepository<PurchaseRequisition, UUID> {

    boolean existsByRequisitionNumber(String requisitionNumber);

    List<PurchaseRequisition> findByStatusOrderByCreatedAtDesc(RequisitionStatus status);

    List<PurchaseRequisition> findAllByOrderByCreatedAtDesc();

    Page<PurchaseRequisition> findAll(Pageable pageable);
    Page<PurchaseRequisition> findByStatus(RequisitionStatus status, Pageable pageable);

    @Query("SELECT COALESCE(SUM(p.totalBudgetAmount), 0) FROM PurchaseRequisition p WHERE p.status IN ('DISBURSED', 'RECEIVED_IN_STOCK')")
    BigDecimal sumTotalDisbursedProcurement();
}
