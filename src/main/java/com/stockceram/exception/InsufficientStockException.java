package com.stockceram.exception;

import lombok.Getter;

import java.math.BigDecimal;

@Getter
public class InsufficientStockException extends RuntimeException {
    private final String productName;
    private final BigDecimal available;
    private final BigDecimal requested;

    public InsufficientStockException(String productName, BigDecimal available, BigDecimal requested) {
        super(String.format("Stock insuffisant pour '%s'. Disponible: %s, Demandé: %s",
                productName, available.toPlainString(), requested.toPlainString()));
        this.productName = productName;
        this.available = available;
        this.requested = requested;
    }
}
