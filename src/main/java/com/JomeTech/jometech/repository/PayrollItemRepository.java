package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.PayrollItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PayrollItemRepository extends JpaRepository<PayrollItem, UUID> {
    Optional<PayrollItem> findByMpesaTransactionRef(String mpesaTransactionRef);
}
