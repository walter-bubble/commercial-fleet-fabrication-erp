package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.EmploymentType;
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
@Table(name = "employees")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "app_user_id")
    private AppUser appUser;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "hired_by_foreman_id",nullable = false)
    private AppUser hiredByForeman;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "enrolled_by_accountant_id",nullable = false)
    private AppUser enrolledByAccountant;

    @Column(name = "full_name",nullable = false)
    private String fullName;

    @Column(name = "national_id",nullable = false,unique = true)
    private String nationalId;

    @Column(name = "phone_number",nullable = false,unique = true)
    private String phoneNumber;

    @Column(name = "job_title",nullable = false)
    private String jobTitle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EmploymentType employmentType;

    @Column(nullable = false,precision = 19,scale = 2)
    private BigDecimal basePayRate;

    @Column(name = "verified_by_foreman", nullable = false)
    private boolean verifiedByForeman = false;

    @Column(name = "enrolled_in_payroll",nullable = false)
    private boolean enrolledInPayroll = false;

    @Column(name = "active",nullable = false)
    private boolean active = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false,updatable = false)
    private Instant createdAt;

}
