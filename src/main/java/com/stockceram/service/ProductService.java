package com.stockceram.service;

import com.stockceram.dto.request.ProductRequest;
import com.stockceram.dto.response.ProductResponse;
import com.stockceram.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

public interface ProductService {

    ProductResponse create(ProductRequest request);

    ProductResponse update(Long id, ProductRequest request);

    void delete(Long id);

    ProductResponse findById(Long id);

    Page<ProductResponse> findAll(Pageable pageable);

    Page<ProductResponse> search(String query, Pageable pageable);

    Page<ProductResponse> findByCategory(Product.Category category, Pageable pageable);

    List<ProductResponse> findLowStockProducts();

    long countLowStockProducts();

    void adjustStock(Long productId, BigDecimal quantity, String reason);
}
