package com.JomeTech.jometech.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SourceType;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "chassis_models")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ChassisModel {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "manufacturer",nullable = false)
    private String manufacturer;

    @Column(name = "model_name",nullable = false,unique = true)
    private String modelName;

    @Column(name = "tonnage_capacity")
    private String tonnageCapacity;

    @Column(name = "active",nullable = false)
    private boolean active = true;

    @CreationTimestamp(source = SourceType.VM)
    @Column(name = "created_at", nullable = false,updatable = false)
    private Instant createdAt;
}
