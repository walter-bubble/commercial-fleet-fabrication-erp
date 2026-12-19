package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.PayrollStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "payroll_batches")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PayrollBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "formulated_by_accountant_id",nullable = false)
    private AppUser formulatedByAccountant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_super_admin_id",nullable = false)
    private AppUser approvedBySuperAdmin;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "disbursed_by_accountant_id",nullable = false)
    private AppUser disbursedByAccountant;

    @OneToMany(mappedBy = "payrollBatch",cascade = CascadeType.ALL,orphanRemoval = true)
    private List<PayrollItem> items = new ArrayList<>();

    @Column(name = "batch_number",nullable = false,unique = true)
    private String batchNumber;

    @Column(name = "period_label",nullable = false,length = 50)
    private String periodLabel;

    @Column(name = "period_start",nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end",nullable = false)
    private LocalDate periodEnd;

    @Column(name = "total_gross_amount",nullable = false,precision = 19,scale = 2)
    private BigDecimal totalGrossAmount = BigDecimal.ZERO;

    @Column(name = "total_deductions",nullable = false,precision = 19,scale = 2)
    private BigDecimal totalDeduction = BigDecimal.ZERO;

    @Column(name = "total_net_payouts",nullable = false,precision = 19,scale = 2)
    private BigDecimal totalNetPayout = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status",nullable = false)
    private PayrollStatus status = PayrollStatus.DRAFT;

    @Column(name = "rejection_reasons")
    private String rejectionReason;

    @CreationTimestamp
    @Column(name = "created_at",nullable = false,updatable = false)
    private Instant createdAt;

    @Column(name = "approved_at",nullable = false)
    private Instant approvedAt;

    @Column(name = "disbursed_at",nullable = false)
    private Instant disbursedAt;
}
