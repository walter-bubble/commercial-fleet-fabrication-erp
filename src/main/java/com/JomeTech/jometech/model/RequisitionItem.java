package com.JomeTech.jometech.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "requisition_item")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class RequisitionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_requisition_id")
    private PurchaseRequisition purchaseRequisition;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inventory_item_id")
    private InventoryItem inventoryItem;

    @Column(name = "requested_quantity",nullable = false,precision = 12,scale = 2)
    private BigDecimal requestedQuantity;

    @Column(name = "quoted_unit_price",precision = 19,scale = 2)
    private BigDecimal quotedUnitPrice = BigDecimal.ZERO;

    @Column(name = "line_total",precision = 19,scale = 2)
    private BigDecimal lineTotal = BigDecimal.ZERO;
}
