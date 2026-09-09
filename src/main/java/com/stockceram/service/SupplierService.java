package com.stockceram.service;

import com.stockceram.dto.request.SupplierRequest;
import com.stockceram.dto.response.SupplierResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

public interface SupplierService {
    SupplierResponse create(SupplierRequest request);
    SupplierResponse update(Long id, SupplierRequest request);
    void delete(Long id);
    SupplierResponse findById(Long id);
    Page<SupplierResponse> findAll(Pageable pageable);
    Page<SupplierResponse> search(String query, Pageable pageable);
    List<SupplierResponse> findAllActive();
}
