package com.iwms.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "supplier_products",
        uniqueConstraints = @UniqueConstraint(columnNames = {"supplier_id", "product_id"}))
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SupplierProduct {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private Boolean active = true;
}
