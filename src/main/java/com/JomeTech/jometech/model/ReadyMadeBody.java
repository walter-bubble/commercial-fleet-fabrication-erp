package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.ReadyMadeBodyStatus;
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
@Table(name = "ready_made_bodies")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ReadyMadeBody {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "body_type_id",nullable = false)
    private BodyType bodyType;

    @Column(name = "title",nullable = false,length = 250)
    private String title;

    @Column(name = "compatible_chassis",nullable = false,length = 300)
    private String compatibleChassis;

    @Column(name = "dimensions",nullable = false)
    private String dimensions;

    @Column(name = "steel_gauge",nullable = false)
    private String steelGauge;

    @Column(name = "current_color",nullable = false)
    private String currentColor;

    @Column(name = "price",nullable = false,precision = 19,scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(name = "status",nullable = false)
    private ReadyMadeBodyStatus status = ReadyMadeBodyStatus.AVAILABLE;

    @ElementCollection
    @CollectionTable(name = "ready_made_body_photos",joinColumns = @JoinColumn(name = "ready_made_body_id"))
    @Column(name = "photo_url",nullable = false)
    private List<String> photoUrls=new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at",nullable = false,updatable = false)
    private Instant createdAt;
}