package com.stockceram.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a registered customer.
 * Customers are identified by phone number (unique business key).
 * Each customer may have a personal profit-margin applied to their sales.
 */
@Entity
@Table(name = "customers", indexes = {
        @Index(name = "idx_customers_phone", columnList = "phone", unique = true),
        @Index(name = "idx_customers_name",  columnList = "name")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customer extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "customer_seq")
    @SequenceGenerator(name = "customer_seq", sequenceName = "seq_customers", allocationSize = 1)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    /** Unique deduplication key. */
    @Column(unique = true, length = 20)
    private String phone;

    @Column(length = 100)
    private String email;

    @Column(length = 200)
    private String address;

    /**
     * Per-customer profit margin applied on top of purchase price.
     * e.g. 30.00 means selling price = purchasePrice * 1.30
     * null means use the product's default selling price.
     */
    @Column(precision = 5, scale = 2)
    private BigDecimal defaultMarginPercent;

    /**
     * Running total of outstanding credit (unpaid debt) across all sales.
     * Updated every time a credit sale is created or a payment is recorded.
     */
    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalDebt = BigDecimal.ZERO;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @OneToMany(mappedBy = "customer", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Sale> sales = new ArrayList<>();
}
