package com.JomeTech.jometech.model;

import com.JomeTech.jometech.enums.Role;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.walter.toolkit.security_starter.user.SecurityUser;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "app_users")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AppUser implements SecurityUser {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "full_name",nullable = false,length = 50)
    private String fullName;

    @Column(name = "email_address",nullable = false,unique = true,length = 100)
    private String emailAddress;

    @Column(name = "phone_number",nullable = false,unique = true,length = 15)
    private String phoneNumber;

    @Column(name = "national_id",nullable = false,unique = true,length = 10)
    private String nationalId;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false,updatable = false)
    private Instant createdAt;

    @JsonIgnore
    @Override
    public String getPassword() {
        return this.passwordHash;
    }

    @Override
    public String getEmailAddress(){
        return this.emailAddress;
    }

    @Override
    public List<String> getRoles() {
        return List.of(this.role.name());
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}