package com.stockceram.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class SupplierRequest {

    @NotBlank(message = "Le code est obligatoire")
    @Size(max = 20)
    private String code;

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 100)
    private String name;

    @Size(max = 200)
    private String address;

    @Size(max = 20)
    private String phone;

    @Size(max = 20)
    private String fax;

    @Email
    @Size(max = 100)
    private String email;

    @Size(max = 100)
    private String contactPerson;

    @Size(max = 50)
    private String ice;

    @Size(max = 50)
    private String rc;

    private String notes;

    private boolean active = true;
}
