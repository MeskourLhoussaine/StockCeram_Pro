package com.stockceram.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Tracks partial / credit payments for a sale.
 * A sale can have multiple payment instalments until remainingAmount reaches zero.
 */
@Entity
@Table(name = "credit_payments", indexes = {
        @Index(name = "idx_credit_sale", columnList = "sale_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreditPayment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "credit_seq")
    @SequenceGenerator(name = "credit_seq", sequenceName = "seq_credit_payments", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    /** Amount collected in this instalment. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amountPaid;

    /** Running remaining balance AFTER this payment was recorded. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal remainingAmount;

    @Column(nullable = false)
    @Builder.Default
    private LocalDateTime paymentDate = LocalDateTime.now();

    @Column(length = 255)
    private String notes;
}
