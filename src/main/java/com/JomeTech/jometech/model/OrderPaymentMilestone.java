package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.PaymentMethod;
import com.JomeTech.jometech.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_payment_milestone")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class OrderPaymentMilestone {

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
    @JoinColumn(name = "verified_by_accountant_id")
    private AppUser verifiedByAccountant;

    @Column(name = "milestone_name",nullable = false)
    private String milestoneName;

    @Column(name = "percentage",nullable = false)
    private Integer percentage;

    @Column(name = "amount_due",nullable = false,precision = 19,scale = 2)
    private BigDecimal amountDue;

    @Column(name = "amount_paid", nullable = false,precision = 19,scale = 2)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method")
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status",nullable = false)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    @Column(name = "transaction_reference")
    private String transactionReference;

    @Column(name = "eft_slip_url")
    private String eftSlipUrl;

    @Column(name = "processing_started_at")
    private Instant processingStartedAt;


    @Column(name = "paid_at")
    private Instant paidAt;

    @CreationTimestamp
    @Column(name = "created_at",updatable = false,nullable = false)
    private Instant createdAt;
}
