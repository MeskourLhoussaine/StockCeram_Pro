package com.stockceram.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CustomerRequest {

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 150)
    private String name;

    @Size(max = 20)
    private String phone;

    @Size(max = 100)
    private String email;

    @Size(max = 200)
    private String address;

    /** Profit margin in % applied on top of purchase price for this customer. */
    private BigDecimal defaultMarginPercent;

    /** Activation status — used when toggling a customer active/inactive. */
    private Boolean active;
}
