package com.JomeTech.jometech.repository;

import com.JomeTech.jometech.model.InventoryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface InventoryItemRepository extends JpaRepository<InventoryItem, UUID> {

    boolean existsByItemCodeIgnoreCase(String itemCode);

    boolean existsByNameIgnoreCase(String name);

    List<InventoryItem> findAllByOrderByNameAsc();

    @Query("SELECT i FROM InventoryItem i WHERE i.quantityInStock <= i.reorderLevel ORDER BY i.name ASC")
    List<InventoryItem> findLowStockItems();
}
