package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.FabricationStage;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "material_issues")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class MaterialIssue {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "build_order_id")
    private BuildOrder buildOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repair_request_id")
    private RepairRequest repairRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventory_item_id")
    private InventoryItem inventoryItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by_foreman_id")
    private AppUser requestedByForeman;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "issued_by_stores_id")
    private AppUser issuedByStores;

    @Column(name = "quantity_issued",nullable = false,precision = 19,scale = 2)
    private BigDecimal quantityIssued;

    @Column(name = "unit_cost_at_issue",nullable = false,precision = 19,scale = 2)
    private BigDecimal unitCostAtIssue;

    @Column(name = "total_cost",nullable = false,precision = 19,scale = 2)
    private BigDecimal totalCost;

    @CreationTimestamp
    @Column(name = "issued_at",nullable = false,updatable = false)
    private Instant issuedAt;
}