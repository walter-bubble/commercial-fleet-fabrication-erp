package com.JomeTech.jometech.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_item")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "item_code",nullable = false,unique = true)
    private String itemCode;

    @Column(name = "name",nullable = false,unique = true)
    private String name;

    @Column(nullable = false)
    private String category;

    @Column(name = "unit_of_measure",nullable = false)
    private String unitOfMeasure;

    @Column(name = "quantity_in_stock",nullable = false,precision = 19,scale = 2)
    private BigDecimal quantityInStock = BigDecimal.ZERO;

    @Column(name = "reorder_level",nullable = false,precision = 19,scale = 2)
    private BigDecimal reorderLevel = BigDecimal.ZERO;

    @Column(name = "unit_cost",nullable = false,precision = 19,scale = 2)
    private BigDecimal unitCost;

    @Version
    @Column(name = "version")
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at",nullable = false,updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
