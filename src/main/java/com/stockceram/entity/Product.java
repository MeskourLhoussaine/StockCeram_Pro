package com.stockceram.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "products", indexes = {
        @Index(name = "idx_products_reference", columnList = "reference", unique = true),
        @Index(name = "idx_products_category", columnList = "category"),
        @Index(name = "idx_products_supplier", columnList = "supplier_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "product_seq")
    @SequenceGenerator(name = "product_seq", sequenceName = "seq_products", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String reference;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Category category;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal purchasePrice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal sellingPrice;

    @Column(nullable = false, precision = 15, scale = 3)
    @Builder.Default
    private BigDecimal quantityInStock = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UnitType unitType;

    @Column(nullable = false, precision = 15, scale = 3)
    @Builder.Default
    private BigDecimal minimumStockAlert = BigDecimal.ZERO;

    @Column(length = 100)
    private String supplierReference;

    @Column(length = 50)
    private String brand;

    @Column(length = 50)
    private String color;

    @Column(length = 100)
    private String dimensions;

    @Column(length = 200)
    private String imageUrl;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<SaleItem> saleItems = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<StockMovement> stockMovements = new ArrayList<>();

    // Computed helper
    @Transient
    public boolean isLowStock() {
        return quantityInStock.compareTo(minimumStockAlert) <= 0;
    }

    @Transient
    public BigDecimal getMargin() {
        if (purchasePrice.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO;
        return sellingPrice.subtract(purchasePrice)
                .divide(purchasePrice, 4, java.math.RoundingMode.HALF_UP)
                .multiply(new BigDecimal("100"));
    }

    public enum Category {
        CARRELAGE_SOL("Carrelage Sol"),
        CARRELAGE_MUR("Carrelage Mur"),
       /* SANITAIRE("Sanitaire"),*/
        ROBINETTERIE("Robinetterie"),
        ACCESSOIRES_SALLE_BAIN("Accessoires Salle de Bain"),
        CIMENT_COLLE("Ciment & Colle");
       /* DECORATION("Décoration"),*/
       /* MATERIAU_CONSTRUCTION("Matériau de Construction"),
        AUTRE("Autre");*/

        private final String label;

        Category(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum UnitType {
        M2("m²"),
        ML("ml"),
        CARTON("Carton"),
        PIECE("Pièce"),
        KG("Kg"),
        SAC("Sac"),
        LITRE("Litre");

        private final String label;

        UnitType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
