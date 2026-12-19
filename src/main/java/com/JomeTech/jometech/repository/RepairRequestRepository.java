package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.model.RepairRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RepairRequestRepository extends JpaRepository<RepairRequest, UUID> {

    Optional<RepairRequest>findByRepairNumber(String repairNumber);

    boolean existsByRepairNumber(String repairNumber);

    List<RepairRequest> findByClientIdOrderByCreatedAtDesc(UUID clientId);

    List<RepairRequest>findByStatusOrderByCreatedAtDesc(OrderStatus status);

    List<RepairRequest>findAllByOrderByCreatedAtDesc();

    // [ADDED] Paginated listing & status filter
    Page<RepairRequest> findAll(Pageable pageable);
    Page<RepairRequest> findByStatus(OrderStatus status, Pageable pageable);


    @Query("SELECT COALESCE(SUM(r.quotedAmount), 0) FROM RepairRequest r WHERE r.status NOT IN ('QUOTE_REQUESTED', 'CANCELLED')")
    BigDecimal sumTotalActiveRepairRevenue();
}
