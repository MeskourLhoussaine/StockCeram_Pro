package com.stockceram.repository;

import com.stockceram.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>,
        JpaSpecificationExecutor<Product> {

    Optional<Product> findByReference(String reference);

    boolean existsByReference(String reference);

    boolean existsByReferenceAndIdNot(String reference, Long id);

    // Low stock products
    @Query("SELECT p FROM Product p WHERE p.quantityInStock <= p.minimumStockAlert AND p.active = true")
    List<Product> findLowStockProducts();

    // Count low stock
    @Query("SELECT COUNT(p) FROM Product p WHERE p.quantityInStock <= p.minimumStockAlert AND p.active = true")
    long countLowStockProducts();

    // Search products
    @Query("""
        SELECT p FROM Product p
        WHERE p.active = true
        AND (
            LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(p.reference) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(p.description) LIKE LOWER(CONCAT('%', :search, '%'))
        )
    """)
    Page<Product> searchProducts(@Param("search") String search, Pageable pageable);

    // By category
    Page<Product> findByCategoryAndActiveTrue(Product.Category category, Pageable pageable);

    // By supplier
    List<Product> findBySupplierId(Long supplierId);

    // Top selling products using sale items
    @Query("""
        SELECT p, SUM(si.quantity) as totalSold
        FROM Product p
        JOIN p.saleItems si
        JOIN si.sale s
        WHERE s.status = 'COMPLETED'
        GROUP BY p
        ORDER BY totalSold DESC
    """)
    List<Object[]> findTopSellingProducts(Pageable pageable);

    // Decrement stock
    @Modifying
    @Query("UPDATE Product p SET p.quantityInStock = p.quantityInStock - :quantity WHERE p.id = :id AND p.quantityInStock >= :quantity")
    int decrementStock(@Param("id") Long id, @Param("quantity") BigDecimal quantity);

    // Increment stock
    @Modifying
    @Query("UPDATE Product p SET p.quantityInStock = p.quantityInStock + :quantity WHERE p.id = :id")
    int incrementStock(@Param("id") Long id, @Param("quantity") BigDecimal quantity);

    List<Product> findByActiveTrue();

    Page<Product> findByActiveTrue(Pageable pageable);
}
