package com.JomeTech.jometech.model;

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
@Table(name = "body_types")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BodyType {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false,unique = true,length = 60)
    private String name;

    @Column(name = "description",nullable = false,length = 500)
    private String description;

    @Column(name = "base_price",nullable = false,precision = 19,scale = 2)
    private BigDecimal basePrice;

    @ElementCollection
    @CollectionTable(name = "body_type_photos",joinColumns = @JoinColumn(name = "body_type_id"))
    @Column(name = "photo_url",nullable = false)
    private List<String>samplePhotosUrls = new ArrayList<>();

    @Column(name = "active",nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at",nullable = false,updatable = false)
    private Instant createdAt;
}