package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.PayrollItem;
import jakarta.persistence.LockModeType;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PayrollItemRepository extends JpaRepository<PayrollItem, UUID> {
    Optional<PayrollItem> findByMpesaTransactionRef(String mpesaTransactionRef);


    Optional<PayrollItem> findFirstByMpesaTransactionRefStartingWith(String prefix);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM PayrollItem i WHERE i.id = :id")
    Optional<PayrollItem> findByIdForUpdate(@Param("id") UUID id);
}
