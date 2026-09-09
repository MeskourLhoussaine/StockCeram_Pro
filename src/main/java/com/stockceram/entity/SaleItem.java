package com.stockceram.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Table(name = "sale_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SaleItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sale_item_seq")
    @SequenceGenerator(name = "sale_item_seq", sequenceName = "seq_sale_items", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false, length = 150)
    private String productName; // snapshot at time of sale

    @Column(nullable = false, length = 50)
    private String productReference; // snapshot

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice; // snapshot at time of sale

    @Column(nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal discountPercent = BigDecimal.ZERO;

    @Column(nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Product.UnitType unitType; // snapshot

    @PrePersist
    @PreUpdate
    public void calculateLineTotal() {
        this.discountAmount = unitPrice
                .multiply(quantity)
                .multiply(discountPercent)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

        this.lineTotal = unitPrice
                .multiply(quantity)
                .subtract(discountAmount)
                .setScale(2, RoundingMode.HALF_UP);
    }

    @Transient
    public BigDecimal getLineTotal() {
        if (lineTotal == null) calculateLineTotal();
        return lineTotal;
    }
}
