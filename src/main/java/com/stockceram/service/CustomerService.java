package com.stockceram.service;

import com.stockceram.dto.request.CustomerRequest;
import com.stockceram.dto.response.CustomerResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

public interface CustomerService {

    CustomerResponse create(CustomerRequest request);

    CustomerResponse update(Long id, CustomerRequest request);

    CustomerResponse findById(Long id);

    List<CustomerResponse> findAll();

    Page<CustomerResponse> search(String query, Pageable pageable);

    /** Record a credit payment against a sale and update customer total debt. */
    CustomerResponse addCreditPayment(Long saleId, BigDecimal amount, String notes);
}
