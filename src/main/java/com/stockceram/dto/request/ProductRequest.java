package com.stockceram.dto.request;

import com.stockceram.entity.Product;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductRequest {

    @NotBlank(message = "La référence est obligatoire")
    @Size(max = 50)
    private String reference;

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 150)
    private String name;

    private String description;

    @NotNull(message = "La catégorie est obligatoire")
    private Product.Category category;

    @NotNull(message = "Le prix d'achat est obligatoire")
    @DecimalMin(value = "0.00", message = "Le prix d'achat doit être positif")
    private BigDecimal purchasePrice;

    @NotNull(message = "Le prix de vente est obligatoire")
    @DecimalMin(value = "0.00", message = "Le prix de vente doit être positif")
    private BigDecimal sellingPrice;

    @NotNull
    @DecimalMin(value = "0.000")
    private BigDecimal quantityInStock;

    @NotNull(message = "L'unité est obligatoire")
    private Product.UnitType unitType;

    @NotNull
    @DecimalMin(value = "0.000")
    private BigDecimal minimumStockAlert;

    @Size(max = 100)
    private String supplierReference;

    @Size(max = 50)
    private String brand;

    @Size(max = 50)
    private String color;

    @Size(max = 100)
    private String dimensions;

    private Long supplierId;

    private boolean active = true;
}
