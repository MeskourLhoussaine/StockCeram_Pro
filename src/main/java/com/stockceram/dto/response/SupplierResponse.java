package com.stockceram.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class SupplierResponse {
    private Long id;
    private String code;
    private String name;
    private String address;
    private String phone;
    private String fax;
    private String email;
    private String contactPerson;
    private String ice;
    private String rc;
    private String notes;
    private boolean active;
    private int productCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
