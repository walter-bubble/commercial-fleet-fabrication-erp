package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.AxleConfiguration;
import com.JomeTech.jometech.enums.FabricationStage;
import com.JomeTech.jometech.enums.OrderStatus;
import com.JomeTech.jometech.enums.OrderType;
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
@Table(name = "build_orders")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BuildOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "client_id",nullable = false)
    private AppUser client;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "chassis_model_id")
    private ChassisModel chassisModel;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "body_type_id",nullable = false)
    private BodyType bodyType;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "ready_made_body_id",nullable = false)
    private ReadyMadeBody readyMadeBody;

    @OneToMany(mappedBy = "buildOrder",cascade = CascadeType.ALL,orphanRemoval = true)
    private List<OrderAddon>addons = new ArrayList<>();

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "quoted_by_sales_id",nullable = false)
    private AppUser quotedBySales;

    @Column(name = "order_number",nullable = false,unique = true)
    private String orderNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_type",nullable = false)
    private OrderType orderType;

    @Column(name = "custom_vehicle_model",nullable = false)
    private String customVehicleModel;

    @Column(name = "registration_number",nullable = false,unique = true)
    private String registrationNumber;

    @Column(name = "chassis_number",nullable = false,unique = true)
    private String chassisNumber;

    @Column(name = "dimensions", nullable = false)
    private String dimensions;

    @Column(name = "steel_gauge",nullable = false)
    private String steelGauge;

    @Column(name = "body_color",nullable = false)
    private String bodyColor;

    @Column(name = "cabin_color")
    private String cabinColor;

    @Column(name = "total_quoted_amount",nullable = false)
    private BigDecimal totalQuotedAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private OrderStatus status = OrderStatus.QUOTE_REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_stage")
    private FabricationStage currentStage;

    @Enumerated(EnumType.STRING)
    @Column(name = "axle_configuration")
    private AxleConfiguration axleConfiguration = AxleConfiguration.NONE;

    @Column(name = "axle_configuration_notes", length = 300)
    private String axleConfigurationNotes;

    @CreationTimestamp
    @Column(name = "created_at",nullable = false,updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}