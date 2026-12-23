package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payroll_items")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PayrollItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payroll_batch_id",nullable = false)
    private PayrollBatch payrollBatch;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employee_id",nullable = false)
    private Employee employee;

    @Column(name = "number_of_days_worked")
    private Integer daysWorked;

    @Column(name = "gross_pay",nullable = false,precision = 19,scale = 2)
    private BigDecimal grossPay;

    @Column(name = "allowances_or_overtime",precision = 19,scale = 2)
    private BigDecimal allowancesOrOvertime = BigDecimal.ZERO;

    @Column(name = "deductions",precision = 19,scale = 2)
    private BigDecimal deductions = BigDecimal.ZERO;

    @Column(name = "net_pay",precision = 19,scale = 2)
    private BigDecimal netPay;

    @Enumerated(EnumType.STRING)
    @Column(name = "payout_status",nullable = false)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(name = "mpesa_transaction_ref",length = 100)
    private String mpesaTransactionRef;

    @Column(name = "attempt_count")
    private Integer attemptCount = 0;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(name = "processing_started_at")
    private Instant processingStartedAt;
}
