package com.stockceram.dto.request;

import com.stockceram.entity.Sale;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class SaleRequest {

    /** ID of a registered customer. When set, overrides clientName/clientPhone. */
    private Long customerId;

    @Size(max = 150)
    private String clientName;

    @Size(max = 20)
    private String clientPhone;

    @NotNull
    @Valid
    @Size(min = 1, message = "La vente doit contenir au moins un article")
    private List<SaleItemRequest> items;

    @DecimalMin("0.00")
    @DecimalMax("100.00")
    private BigDecimal discountPercent = BigDecimal.ZERO;

    @DecimalMin("0.00")
    @DecimalMax("100.00")
    private BigDecimal taxPercent = new BigDecimal("20.00");

    @NotNull
    @DecimalMin("0.00")
    private BigDecimal amountPaid;

    @NotNull
    private Sale.PaymentMethod paymentMethod;

    private String notes;

    @Data
    public static class SaleItemRequest {

        @NotNull(message = "Le produit est obligatoire")
        private Long productId;

        @NotNull
        @DecimalMin(value = "0.001", message = "La quantité doit être positive")
        private BigDecimal quantity;

        /**
         * If null or zero, the price is calculated from the customer's margin
         * (or the product's default selling price if no margin is set).
         */
        @DecimalMin("0.00")
        private BigDecimal unitPrice;

        @DecimalMin("0.00")
        @DecimalMax("100.00")
        private BigDecimal discountPercent = BigDecimal.ZERO;
    }
}
