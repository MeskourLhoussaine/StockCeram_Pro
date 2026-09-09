package com.stockceram.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CustomerResponse {
    private Long id;
    private String name;
    private String phone;
    private String email;
    private String address;
    private BigDecimal defaultMarginPercent;
    private BigDecimal totalDebt;
    private boolean active;
    private LocalDateTime createdAt;
}
