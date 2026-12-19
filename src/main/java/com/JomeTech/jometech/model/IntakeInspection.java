package com.JomeTech.jometech.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "intake_inspections")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class IntakeInspection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "inspected_by_id",nullable = false)
    private AppUser inspectedBy;

    @OneToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "build_order_id",nullable = false)
    private BuildOrder buildOrder;

    @OneToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "repair_request_id",nullable = false)
    private RepairRequest repairRequest;

    @Column(name = "odometer_reading",length = 30)
    private String odometerReading;

    @Column(name = "fuel_level")
    private String fuelLevel;

    @Column(name = "existing_damages_notes")
    private String existingDamagesNotes;

    @Column(name = "accessories_in_cab")
    private String accessoriesInCab;

    @ElementCollection
    @CollectionTable(name = "intake_inspection_photos",joinColumns = @JoinColumn(name = "inspection_id"))
    @Column(name = "photo_url",nullable = false)
    private List<String> intakePhotoUrls = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "inspected_at",nullable = false,updatable = false)
    private Instant inspectedAt;
}
