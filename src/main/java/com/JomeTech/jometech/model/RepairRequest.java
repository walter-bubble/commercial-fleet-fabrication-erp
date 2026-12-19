package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.enums.RepairCategory;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "repair_requests")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class RepairRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "client_id",nullable = false)
    private AppUser client;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "assessed_by_id",nullable = false)
    private AppUser assessedBy;

    @Column(name = "repair_number",nullable = false,unique = true)
    private String repairNumber;

    @Column(name = "vehicle_model",nullable = false,length = 80)
    private String vehicleModel;

    @Column(name = "registration_number",nullable = false,unique = true)
    private String registrationNumber;

    @Column(name = "chassis_number",unique = true)
    private String chassisNumber;

    @Column(name = "problem_description", nullable = false, length = 1000)
    private String problemDescription;

    @ElementCollection(targetClass = RepairCategory.class)
    @CollectionTable(name = "repair_request_categories",joinColumns = @JoinColumn(name = "repair_request_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "category",nullable = false)
    private List<RepairCategory> repairCategories = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "repair_damage_photos", joinColumns = @JoinColumn(name = "repair_request_id"))
    @Column(name = "photo_url", nullable = false)
    private List<String> damagePhotoUrls = new ArrayList<>();


    @Column(name = "quoted_amount",precision = 19,scale = 2)
    private BigDecimal quotedAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status",nullable = false)
    private OrderStatus status = OrderStatus.QUOTE_REQUEST;

    @CreationTimestamp
    @Column(name = "created_at",nullable = false,updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}
