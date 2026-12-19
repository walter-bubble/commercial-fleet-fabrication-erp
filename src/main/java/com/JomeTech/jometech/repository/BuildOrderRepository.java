package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.model.BuildOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BuildOrderRepository extends JpaRepository<BuildOrder, UUID> {

    Optional<BuildOrder> findByOrderNumber(String orderNumber);
    boolean existsByOrderNumber(String orderNumber);
    List<BuildOrder>findByClientIdOrderByCreatedAtDesc(UUID clientId);
    List<BuildOrder>findByStatusOrderByCreatedAtDesc(OrderStatus status);
    List<BuildOrder>findAllByOrderByCreatedAtDesc();
    @Query("SELECT COALESCE(SUM(b.totalQuotedAmount), 0) FROM BuildOrder b WHERE b.status NOT IN ('QUOTE_REQUESTED', 'CANCELLED')")
    BigDecimal sumTotalActiveQuotedRevenue();

    Page<BuildOrder> findByStatus(OrderStatus status, Pageable pageable);
}
