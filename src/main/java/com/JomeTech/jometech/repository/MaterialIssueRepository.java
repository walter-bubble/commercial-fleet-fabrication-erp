package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.MaterialIssue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface MaterialIssueRepository extends JpaRepository<MaterialIssue, UUID> {

    List<MaterialIssue> findByBuildOrderIdOrderByIssuedAtDesc(UUID buildOrderId);

    List<MaterialIssue> findByRepairRequestIdOrderByIssuedAtDesc(UUID repairRequestId);

    @Query("SELECT COALESCE(SUM(m.totalCost), 0) FROM MaterialIssue m WHERE m.buildOrder.id = :buildOrderId")
    BigDecimal sumTotalMaterialCostByBuildOrderId(@Param("buildOrderId") UUID buildOrderId);

    @Query("SELECT COALESCE(SUM(m.totalCost), 0) FROM MaterialIssue m WHERE m.repairRequest.id = :repairRequestId")
    BigDecimal sumTotalMaterialCostByRepairRequestId(@Param("repairRequestId") UUID repairRequestId);

    @Query("SELECT COALESCE(SUM(m.totalCost), 0) FROM MaterialIssue m")
    BigDecimal sumAllMaterialCosts();
}
