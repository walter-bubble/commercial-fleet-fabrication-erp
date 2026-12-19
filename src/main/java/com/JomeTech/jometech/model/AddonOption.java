package com.JomeTech.jometech.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "addon_options")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class AddonOption {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "name",nullable = false,unique = true)
    private String name;

    @Column(name = "description",nullable = false)
    private String description;

    @Column(name = "unit_price",nullable = false,precision = 19,scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false,name = "active")
    private boolean active = true;
}