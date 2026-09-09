package com.stockceram.service;

import com.stockceram.dto.request.SaleRequest;
import com.stockceram.dto.response.SaleResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.List;

public interface SaleService {
    SaleResponse createSale(SaleRequest request);
    SaleResponse findById(Long id);
    SaleResponse findByInvoiceNumber(String invoiceNumber);
    Page<SaleResponse> findAll(Pageable pageable);
    List<SaleResponse> findByDateRange(LocalDate from, LocalDate to);
    void cancelSale(Long id);
    byte[] generateInvoicePdf(Long saleId);
}
