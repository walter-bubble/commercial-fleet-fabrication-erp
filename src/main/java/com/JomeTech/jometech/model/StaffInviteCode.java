package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.Role;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "staff_invite_code")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class StaffInviteCode {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "created_by_id",nullable = false)
    private AppUser createdBy;

    @Column(name = "invite_code", nullable = false,unique = true)
    private String inviteCode;

    @Column(name = "target_email", nullable = false)
    private String targetEmailAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role assignedRole;

    @Column(nullable = false)
    private boolean used=false;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @CreationTimestamp
    @Column(name = "created_at",updatable = false)
    private Instant createdAt;
}
