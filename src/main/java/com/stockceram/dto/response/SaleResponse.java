package com.stockceram.dto.response;

import com.stockceram.entity.Product;
import com.stockceram.entity.Sale;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class SaleResponse {
    private Long id;
    private String invoiceNumber;
    private LocalDateTime saleDate;
    private String cashierName;
    // Customer
    private Long customerId;
    private String customerName;
    private String clientName;
    private String clientPhone;
    // Amounts
    private BigDecimal subtotal;
    private BigDecimal discountPercent;
    private BigDecimal discountAmount;
    private BigDecimal taxPercent;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private BigDecimal amountPaid;
    private BigDecimal changeAmount;
    private BigDecimal remainingAmount;
    // Payment
    private Sale.PaymentMethod paymentMethod;
    private String paymentMethodLabel;
    private Sale.SaleStatus status;
    private String notes;
    private List<SaleItemResponse> items;
    private LocalDateTime createdAt;

    @Data
    public static class SaleItemResponse {
        private Long id;
        private Long productId;
        private String productName;
        private String productReference;
        private BigDecimal quantity;
        private BigDecimal unitPrice;
        private BigDecimal discountPercent;
        private BigDecimal discountAmount;
        private BigDecimal lineTotal;
        private Product.UnitType unitType;
        private String unitTypeLabel;
    }
}
