package com.JomeTech.jometech.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "order_addons")
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class OrderAddon {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "build_order_id",nullable = false)
    private BuildOrder buildOrder;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "addon_option_id",nullable = false)
    private AddonOption addonOption;

    @Column(name = "quantity",nullable = false)
    private Integer quantity = 1;

    @Column(name = "locked_unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal lockedUnitPrice;
}
