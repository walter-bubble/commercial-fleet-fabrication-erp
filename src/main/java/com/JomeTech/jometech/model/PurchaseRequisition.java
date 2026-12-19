package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.PaymentMethod;
import com.JomeTech.jometech.enums.RequisitionStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "purchase_requisition")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PurchaseRequisition {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_by_stores_id")
    private AppUser requestedByStores;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "budgeted_by_accountant_id")
    private AppUser budgetedByAccountant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_super_admin_id")
    private AppUser approvedBySuperAdmin;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "disbursed_by_accountant_id")
    private AppUser disbursedByAccountant;

    @OneToMany(mappedBy = "purchaseRequisition",cascade = CascadeType.ALL,orphanRemoval = true)
    private List<RequisitionItem>items = new ArrayList<>();

    @Column(name = "requisition_number",nullable = false,unique = true)
    private String requisitionNumber;

    @Column(name = "supplier_name", nullable = false)
    private String supplierName;

    @Column(name = "supplier_phone_or_paybill")
    private String supplierPhoneOrPaybill;

    @Column(name = "total_budget_amount",precision = 19,scale = 2)
    private BigDecimal totalBudgetAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "requisition_status",nullable = false)
    private RequisitionStatus status = RequisitionStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "disbursement_method",nullable = false)
    private PaymentMethod paymentMethod;

    @Column(name = "disbursement_reference")
    private String disbursementReference;

    @Column(name = "rejection_reason",length = 100)
    private String rejectionReason;

    @CreationTimestamp
    @Column(name = "created_at",nullable = false,updatable = false)
    private Instant createdAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "disbursed_at")
    private Instant disbursedAt;

    @Column(name = "received_stock_at")
    private Instant receivedInStockAt;
}
