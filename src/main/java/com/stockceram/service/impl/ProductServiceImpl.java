package com.stockceram.service.impl;

import com.stockceram.dto.request.ProductRequest;
import com.stockceram.dto.response.ProductResponse;
import com.stockceram.entity.Product;
import com.stockceram.entity.StockMovement;
import com.stockceram.entity.Supplier;
import com.stockceram.entity.User;
import com.stockceram.exception.BusinessException;
import com.stockceram.exception.ResourceNotFoundException;
import com.stockceram.repository.ProductRepository;
import com.stockceram.repository.StockMovementRepository;
import com.stockceram.repository.SupplierRepository;
import com.stockceram.repository.UserRepository;
import com.stockceram.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final StockMovementRepository stockMovementRepository;
    private final UserRepository userRepository;

    @Override
    public ProductResponse create(ProductRequest request) {
        if (productRepository.existsByReference(request.getReference())) {
            throw new BusinessException("La référence '" + request.getReference() + "' existe déjà", "DUPLICATE_REFERENCE");
        }

        Product product = mapToEntity(request, new Product());
        product = productRepository.save(product);
        log.info("Product created: {} - {}", product.getReference(), product.getName());

        // Record initial stock movement if qty > 0
        if (product.getQuantityInStock().compareTo(BigDecimal.ZERO) > 0) {
            recordStockMovement(product, StockMovement.MovementType.PURCHASE,
                    product.getQuantityInStock(), BigDecimal.ZERO, product.getQuantityInStock(),
                    "Stock initial");
        }

        return mapToResponse(product);
    }

    @Override
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findProductOrThrow(id);

        if (productRepository.existsByReferenceAndIdNot(request.getReference(), id)) {
            throw new BusinessException("La référence '" + request.getReference() + "' existe déjà", "DUPLICATE_REFERENCE");
        }

        BigDecimal oldQty = product.getQuantityInStock();
        mapToEntity(request, product);
        product = productRepository.save(product);

        // Record stock adjustment if quantity changed
        BigDecimal newQty = product.getQuantityInStock();
        if (oldQty.compareTo(newQty) != 0) {
            BigDecimal diff = newQty.subtract(oldQty);
            StockMovement.MovementType type = diff.compareTo(BigDecimal.ZERO) > 0
                    ? StockMovement.MovementType.ADJUSTMENT_POSITIVE
                    : StockMovement.MovementType.ADJUSTMENT_NEGATIVE;
            recordStockMovement(product, type, diff.abs(), oldQty, newQty, "Ajustement produit");
        }

        log.info("Product updated: {} - {}", product.getReference(), product.getName());
        return mapToResponse(product);
    }

    @Override
    public void delete(Long id) {
        Product product = findProductOrThrow(id);
        // Soft delete — preserve historical data
        product.setActive(false);
        productRepository.save(product);
        log.info("Product soft-deleted: {} - {}", product.getReference(), product.getName());
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return mapToResponse(findProductOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> findAll(Pageable pageable) {
        return productRepository.findByActiveTrue(pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> search(String query, Pageable pageable) {
        return productRepository.searchProducts(query, pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProductResponse> findByCategory(Product.Category category, Pageable pageable) {
        return productRepository.findByCategoryAndActiveTrue(category, pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> findLowStockProducts() {
        return productRepository.findLowStockProducts()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public long countLowStockProducts() {
        return productRepository.countLowStockProducts();
    }

    @Override
    public void adjustStock(Long productId, BigDecimal quantity, String reason) {
        Product product = findProductOrThrow(productId);
        BigDecimal oldQty = product.getQuantityInStock();
        BigDecimal newQty = oldQty.add(quantity);

        if (newQty.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("Stock insuffisant pour ce produit", "INSUFFICIENT_STOCK");
        }

        product.setQuantityInStock(newQty);
        productRepository.save(product);

        StockMovement.MovementType type = quantity.compareTo(BigDecimal.ZERO) > 0
                ? StockMovement.MovementType.ADJUSTMENT_POSITIVE
                : StockMovement.MovementType.ADJUSTMENT_NEGATIVE;

        recordStockMovement(product, type, quantity.abs(), oldQty, newQty, reason);
        log.info("Stock adjusted for product {}: {} -> {}", product.getReference(), oldQty, newQty);
    }

    // --- Private helpers ---

    private Product findProductOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Produit non trouvé avec l'ID: " + id));
    }

    private Product mapToEntity(ProductRequest request, Product product) {
        product.setReference(request.getReference().trim().toUpperCase());
        product.setName(request.getName().trim());
        product.setDescription(request.getDescription());
        product.setCategory(request.getCategory());
        product.setPurchasePrice(request.getPurchasePrice());
        product.setSellingPrice(request.getSellingPrice());
        product.setQuantityInStock(request.getQuantityInStock());
        product.setUnitType(request.getUnitType());
        product.setMinimumStockAlert(request.getMinimumStockAlert());
        product.setSupplierReference(request.getSupplierReference());
        product.setBrand(request.getBrand());
        product.setColor(request.getColor());
        product.setDimensions(request.getDimensions());
        product.setActive(request.isActive());

        if (request.getSupplierId() != null) {
            Supplier supplier = supplierRepository.findById(request.getSupplierId())
                    .orElseThrow(() -> new ResourceNotFoundException("Fournisseur non trouvé"));
            product.setSupplier(supplier);
        }

        return product;
    }

    private ProductResponse mapToResponse(Product p) {
        ProductResponse r = new ProductResponse();
        r.setId(p.getId());
        r.setReference(p.getReference());
        r.setName(p.getName());
        r.setDescription(p.getDescription());
        r.setCategory(p.getCategory());
        r.setCategoryLabel(p.getCategory().getLabel());
        r.setPurchasePrice(p.getPurchasePrice());
        r.setSellingPrice(p.getSellingPrice());
        r.setQuantityInStock(p.getQuantityInStock());
        r.setUnitType(p.getUnitType());
        r.setUnitTypeLabel(p.getUnitType().getLabel());
        r.setMinimumStockAlert(p.getMinimumStockAlert());
        r.setSupplierReference(p.getSupplierReference());
        r.setBrand(p.getBrand());
        r.setColor(p.getColor());
        r.setDimensions(p.getDimensions());
        r.setActive(p.isActive());
        r.setLowStock(p.isLowStock());
        r.setMargin(p.getMargin());
        r.setCreatedAt(p.getCreatedAt());
        r.setUpdatedAt(p.getUpdatedAt());

        if (p.getSupplier() != null) {
            r.setSupplierId(p.getSupplier().getId());
            r.setSupplierName(p.getSupplier().getName());
        }

        return r;
    }

    private void recordStockMovement(Product product, StockMovement.MovementType type,
                                     BigDecimal quantity, BigDecimal before, BigDecimal after,
                                     String reason) {
        String username = SecurityContextHolder.getContext().getAuthentication() != null
                ? SecurityContextHolder.getContext().getAuthentication().getName()
                : "system";

        User user = userRepository.findByUsername(username).orElse(null);

        StockMovement movement = StockMovement.builder()
                .product(product)
                .movementType(type)
                .quantity(quantity)
                .quantityBefore(before)
                .quantityAfter(after)
                .movementDate(LocalDateTime.now())
                .reason(reason)
                .performedBy(user)
                .build();

        stockMovementRepository.save(movement);
    }
}
