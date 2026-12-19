package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.enums.PaymentStatus;
import com.JomeTech.jometech.model.OrderPaymentMilestone;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderPaymentMilestoneRepository extends JpaRepository<OrderPaymentMilestone, UUID> {

    List<OrderPaymentMilestone> findByBuildOrderIdOrderByCreatedAtAsc(UUID buildOrderId);

    List<OrderPaymentMilestone> findByRepairRequestIdOrderByCreatedAtAsc(UUID repairRequestId);

    List<OrderPaymentMilestone> findByPaymentStatusOrderByCreatedAtDesc(PaymentStatus paymentStatus);

    Optional<OrderPaymentMilestone> findByTransactionReference(String transactionReference);

    @Query("SELECT COALESCE(SUM(m.amountPaid), 0) FROM OrderPaymentMilestone m WHERE m.buildOrder.id = :buildOrderId AND m.paymentStatus = 'PAID'")
    BigDecimal sumPaidAmountByBuildOrderId(@Param("buildOrderId") UUID buildOrderId);

    @Query("SELECT COALESCE(SUM(m.amountPaid), 0) FROM OrderPaymentMilestone m WHERE m.repairRequest.id = :repairRequestId AND m.paymentStatus = 'PAID'")
    BigDecimal sumPaidAmountByRepairRequestId(@Param("repairRequestId") UUID repairRequestId);
}
