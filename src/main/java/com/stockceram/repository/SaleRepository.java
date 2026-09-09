package com.stockceram.repository;

import com.stockceram.entity.Sale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long> {

    Optional<Sale> findByInvoiceNumber(String invoiceNumber);

    boolean existsByInvoiceNumber(String invoiceNumber);

    // Daily revenue
    @Query("""
        SELECT COALESCE(SUM(s.totalAmount), 0)
        FROM Sale s
        WHERE s.saleDate >= :startDate AND s.saleDate < :endDate
        AND s.status = 'COMPLETED'
    """)
    BigDecimal calculateRevenueBetween(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    // Count sales in period
    @Query("""
        SELECT COUNT(s)
        FROM Sale s
        WHERE s.saleDate >= :startDate AND s.saleDate < :endDate
        AND s.status = 'COMPLETED'
    """)
    long countSalesBetween(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    // Sales by cashier
    Page<Sale> findByCashierId(Long cashierId, Pageable pageable);

    // Sales in date range
    @Query("""
        SELECT s FROM Sale s
        WHERE s.saleDate BETWEEN :startDate AND :endDate
        ORDER BY s.saleDate DESC
    """)
    List<Sale> findSalesInRange(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    // Last N sales
    List<Sale> findTop10ByStatusOrderBySaleDateDesc(Sale.SaleStatus status);

    // Monthly revenue grouped (last N months)
    @Query(value = """
        SELECT
            EXTRACT(YEAR FROM sale_date) as year,
            EXTRACT(MONTH FROM sale_date) as month,
            COALESCE(SUM(total_amount), 0) as revenue,
            COUNT(*) as count
        FROM sales
        WHERE status = 'COMPLETED'
        AND sale_date >= :since
        GROUP BY year, month
        ORDER BY year ASC, month ASC
    """, nativeQuery = true)
    List<Object[]> findMonthlyRevenue(@Param("since") LocalDateTime since);

    // Annual revenue grouped (all years)
    @Query(value = """
        SELECT
            EXTRACT(YEAR FROM sale_date) as year,
            COALESCE(SUM(total_amount), 0) as revenue,
            COUNT(*) as count
        FROM sales
        WHERE status = 'COMPLETED'
        GROUP BY year
        ORDER BY year ASC
    """, nativeQuery = true)
    List<Object[]> findAnnualRevenue();

    // Revenue for a specific year, grouped by month
    @Query(value = """
        SELECT
            EXTRACT(MONTH FROM sale_date) as month,
            COALESCE(SUM(total_amount), 0) as revenue,
            COUNT(*) as count
        FROM sales
        WHERE status = 'COMPLETED'
        AND EXTRACT(YEAR FROM sale_date) = :year
        GROUP BY month
        ORDER BY month ASC
    """, nativeQuery = true)
    List<Object[]> findMonthlyRevenueByYear(@Param("year") int year);

    // Annual total revenue
    @Query("""
        SELECT COALESCE(SUM(s.totalAmount), 0)
        FROM Sale s
        WHERE s.saleDate >= :startDate AND s.saleDate < :endDate
        AND s.status = 'COMPLETED'
    """)
    BigDecimal calculateAnnualRevenue(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    // Count sales in a year
    @Query("""
        SELECT COUNT(s)
        FROM Sale s
        WHERE s.saleDate >= :startDate AND s.saleDate < :endDate
        AND s.status = 'COMPLETED'
    """)
    long countAnnualSales(
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate
    );

    // Latest invoice number prefix for generation
    @Query(value = "SELECT MAX(invoice_number) FROM sales WHERE invoice_number LIKE :prefix || '%'",
            nativeQuery = true)
    Optional<String> findMaxInvoiceNumberByPrefix(@Param("prefix") String prefix);
}
