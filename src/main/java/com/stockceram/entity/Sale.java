package com.stockceram.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sales", indexes = {
        @Index(name = "idx_sales_invoice_number", columnList = "invoiceNumber", unique = true),
        @Index(name = "idx_sales_date", columnList = "saleDate"),
        @Index(name = "idx_sales_cashier", columnList = "cashier_id"),
        @Index(name = "idx_sales_customer", columnList = "customer_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Sale extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sale_seq")
    @SequenceGenerator(name = "sale_seq", sequenceName = "seq_sales", allocationSize = 1)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String invoiceNumber;

    @Column(nullable = false)
    private LocalDateTime saleDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cashier_id", nullable = false)
    private User cashier;

    /** Registered customer (optional — walk-in sales can omit). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Column(length = 150)
    private String clientName;

    @Column(length = 20)
    private String clientPhone;

    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(precision = 5, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal discountPercent = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(precision = 5, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal taxPercent = new BigDecimal("20.00"); // TVA 20% Maroc

    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal changeAmount = BigDecimal.ZERO;

    /**
     * Amount still owed by the customer after the sale.
     * Zero for fully-paid sales; positive for credit/partial-payment sales.
     */
    @Column(precision = 12, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal remainingAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private PaymentMethod paymentMethod = PaymentMethod.CASH;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private SaleStatus status = SaleStatus.COMPLETED;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<SaleItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<CreditPayment> creditPayments = new ArrayList<>();

    public void addItem(SaleItem item) {
        items.add(item);
        item.setSale(this);
        recalculateTotals();
    }

    public void removeItem(SaleItem item) {
        items.remove(item);
        item.setSale(null);
        recalculateTotals();
    }

    public void recalculateTotals() {
        this.subtotal = items.stream()
                .map(SaleItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        this.discountAmount = subtotal
                .multiply(discountPercent)
                .divide(new BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP);

        BigDecimal afterDiscount = subtotal.subtract(discountAmount);
        this.taxAmount = afterDiscount
                .multiply(taxPercent)
                .divide(new BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP);

        this.totalAmount = afterDiscount.add(taxAmount);

        if (amountPaid.compareTo(totalAmount) >= 0) {
            this.changeAmount    = amountPaid.subtract(totalAmount);
            this.remainingAmount = BigDecimal.ZERO;
        } else {
            this.changeAmount    = BigDecimal.ZERO;
            this.remainingAmount = totalAmount.subtract(amountPaid);
        }
    }

    public enum PaymentMethod {
        CASH("Espèces"),
        CARD("Carte Bancaire"),
        CHEQUE("Chèque"),
        TRANSFER("Virement"),
        CREDIT("Crédit");

        private final String label;

        PaymentMethod(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public enum SaleStatus {
        COMPLETED, CANCELLED, REFUNDED
    }
}
