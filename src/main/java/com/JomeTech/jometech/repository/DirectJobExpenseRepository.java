package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.DirectJobExpense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface DirectJobExpenseRepository extends JpaRepository<DirectJobExpense, UUID> {

    List<DirectJobExpense> findByBuildOrderIdOrderByCreatedAtDesc(UUID buildOrderId);

    List<DirectJobExpense> findByRepairRequestIdOrderByCreatedAtDesc(UUID repairRequestId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM DirectJobExpense e WHERE e.buildOrder.id = :buildOrderId AND e.status = com.JomeTech.jometech.enums.ExpenseStatus.APPROVED")
    BigDecimal sumTotalExpensesByBuildOrderId(@Param("buildOrderId") UUID buildOrderId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM DirectJobExpense e WHERE e.repairRequest.id = :repairRequestId AND e.status = com.JomeTech.jometech.enums.ExpenseStatus.APPROVED")
    BigDecimal sumTotalExpensesByRepairRequestId(@Param("repairRequestId") UUID repairRequestId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM DirectJobExpense e WHERE e.status = com.JomeTech.jometech.enums.ExpenseStatus.APPROVED")
    BigDecimal sumAllDirectJobExpenses();
}
