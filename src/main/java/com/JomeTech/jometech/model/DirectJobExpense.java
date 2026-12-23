package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.ExpenseStatus;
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
@Table(name = "direct_job_expenses")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class DirectJobExpense {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "builder_order_id")
    private BuildOrder buildOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repair_request_id")
    private RepairRequest repairRequest;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by_accountant_id",nullable = false)
    private AppUser recordedByAccountant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_super_admin_id")
    private AppUser approvedBySuperAdmin;

    @Column(nullable = false,length = 250)
    private String description;

    @Column(nullable = false,precision = 19,scale = 2)
    private BigDecimal amount;

    @Column(name = "receipt_url")
    private String receiptUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ExpenseStatus status = ExpenseStatus.PENDING_SUPER_ADMIN_APPROVAL;

    @Column(name = "rejection_reason", length = 300)
    private String rejectionReason;

    @CreationTimestamp
    @Column(name = "created_at",nullable = false,updatable = false)
    private Instant createdAt;
}
