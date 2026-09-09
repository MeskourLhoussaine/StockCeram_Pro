package com.stockceram.dto.response;

import com.stockceram.entity.Product;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ProductResponse {
    private Long id;
    private String reference;
    private String name;
    private String description;
    private Product.Category category;
    private String categoryLabel;
    private BigDecimal purchasePrice;
    private BigDecimal sellingPrice;
    private BigDecimal quantityInStock;
    private Product.UnitType unitType;
    private String unitTypeLabel;
    private BigDecimal minimumStockAlert;
    private String supplierReference;
    private String brand;
    private String color;
    private String dimensions;
    private boolean active;
    private boolean lowStock;
    private BigDecimal margin;
    private Long supplierId;
    private String supplierName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
