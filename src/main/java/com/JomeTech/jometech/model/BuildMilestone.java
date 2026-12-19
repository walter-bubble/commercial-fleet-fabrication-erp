package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.FabricationStage;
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
@Table(name = "build_milestones")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class BuildMilestone {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "build_order_id",nullable = false)
    private BuildOrder buildOrder;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "updated_by_id",nullable = false)
    private AppUser updatedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "fabrication_stage", nullable = false)
    private FabricationStage stage;

    @Column(name = "foreman_notes",length= 500)
    private String foremanNotes;

    @ElementCollection
    @CollectionTable(name = "milestone_progress_photos",joinColumns = @JoinColumn(name = "milestone_id"))
    @Column(name = "photo_url",nullable = false)
    private List<String> progressPhotoUrls = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "completed_at",nullable = false,updatable = false)
    private Instant completedAt;
}
