package com.stockceram.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "stock_movements", indexes = {
        @Index(name = "idx_stock_mov_product", columnList = "product_id"),
        @Index(name = "idx_stock_mov_date", columnList = "movementDate")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockMovement extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "stock_mov_seq")
    @SequenceGenerator(name = "stock_mov_seq", sequenceName = "seq_stock_movements", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MovementType movementType;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantity;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantityBefore;

    @Column(nullable = false, precision = 15, scale = 3)
    private BigDecimal quantityAfter;

    @Column(nullable = false)
    private LocalDateTime movementDate;

    @Column(length = 100)
    private String reference; // e.g., invoice number

    @Column(columnDefinition = "TEXT")
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "performed_by")
    private User performedBy;

    public enum MovementType {
        SALE("Vente"),
        PURCHASE("Achat"),
        ADJUSTMENT_POSITIVE("Ajustement +"),
        ADJUSTMENT_NEGATIVE("Ajustement -"),
        RETURN("Retour"),
        LOSS("Perte");

        private final String label;

        MovementType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
