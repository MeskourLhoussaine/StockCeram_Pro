package com.stockceram.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreditPaymentRequest {

    @NotNull
    private Long saleId;

    @NotNull
    @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à zéro")
    private BigDecimal amountPaid;

    private String notes;
}
