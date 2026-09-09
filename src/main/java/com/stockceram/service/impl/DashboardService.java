package com.stockceram.service.impl;

import com.stockceram.dto.response.DashboardResponse;
import com.stockceram.dto.response.ProductResponse;
import com.stockceram.dto.response.SaleResponse;
import com.stockceram.entity.Product;
import com.stockceram.entity.Sale;
import com.stockceram.repository.ProductRepository;
import com.stockceram.repository.SaleRepository;
import com.stockceram.repository.SupplierRepository;
import com.stockceram.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class DashboardService {

    private final SaleRepository     saleRepository;
    private final ProductRepository  productRepository;
    private final SupplierRepository supplierRepository;
    private final ProductService     productService;
    private final SaleServiceImpl    saleService;

    public DashboardResponse getDashboardData() {
        LocalDateTime now           = LocalDateTime.now();
        LocalDate     today         = LocalDate.now();

        // ── Periods ──────────────────────────────────────────────────────────
        LocalDateTime startOfDay    = today.atStartOfDay();
        LocalDateTime startOfMonth  = today.withDayOfMonth(1).atStartOfDay();
        LocalDateTime endOfMonth    = startOfMonth.plusMonths(1);
        LocalDateTime startOfYear   = today.withDayOfYear(1).atStartOfDay();
        LocalDateTime endOfYear     = startOfYear.plusYears(1);

        // ── KPIs ─────────────────────────────────────────────────────────────
        BigDecimal dailyRevenue   = saleRepository.calculateRevenueBetween(startOfDay, now);
        BigDecimal monthlyRevenue = saleRepository.calculateRevenueBetween(startOfMonth, endOfMonth);
        BigDecimal annualRevenue  = saleRepository.calculateAnnualRevenue(startOfYear, endOfYear);

        long dailyCount   = saleRepository.countSalesBetween(startOfDay, now);
        long monthlyCount = saleRepository.countSalesBetween(startOfMonth, endOfMonth);
        long annualCount  = saleRepository.countAnnualSales(startOfYear, endOfYear);

        long totalProducts  = productRepository.count();
        long lowStockCount  = productRepository.countLowStockProducts();
        long totalSuppliers = supplierRepository.count();

        // ── Low stock ────────────────────────────────────────────────────────
        List<ProductResponse> lowStockProducts = productService.findLowStockProducts();

        // ── Top 5 selling products ───────────────────────────────────────────
        List<DashboardResponse.TopProductResponse> topProducts = new ArrayList<>();
        List<Object[]> rawTop = productRepository.findTopSellingProducts(PageRequest.of(0, 5));
        for (Object[] row : rawTop) {
            Product    p   = (Product)    row[0];
            BigDecimal qty = (BigDecimal) row[1];
            topProducts.add(DashboardResponse.TopProductResponse.builder()
                    .productId(p.getId())
                    .productName(p.getName())
                    .productReference(p.getReference())
                    .totalSold(qty)
                    .revenue(qty.multiply(p.getSellingPrice()))
                    .build());
        }

        // ── Recent sales (last 10) ───────────────────────────────────────────
        List<SaleResponse> recentSales = saleRepository
                .findTop10ByStatusOrderBySaleDateDesc(Sale.SaleStatus.COMPLETED)
                .stream()
                .map(saleService::mapToResponse)
                .collect(Collectors.toList());

        // ── Monthly chart — last 12 months, chronological ───────────────────
        List<DashboardResponse.MonthlyRevenueResponse> monthlyChart = new ArrayList<>();
        List<Object[]> monthlyData = saleRepository.findMonthlyRevenue(
                LocalDateTime.now().minusMonths(11).withDayOfMonth(1).toLocalDate().atStartOfDay());
        for (Object[] row : monthlyData) {
            int        year    = ((Number) row[0]).intValue();
            int        month   = ((Number) row[1]).intValue();
            BigDecimal revenue = (BigDecimal) row[2];
            long       count   = ((Number) row[3]).longValue();
            String monthLabel  = Month.of(month)
                    .getDisplayName(TextStyle.SHORT, Locale.FRENCH)
                    .substring(0, 1).toUpperCase()
                    + Month.of(month)
                    .getDisplayName(TextStyle.SHORT, Locale.FRENCH)
                    .substring(1)
                    + " " + year;
            monthlyChart.add(DashboardResponse.MonthlyRevenueResponse.builder()
                    .year(year).month(month)
                    .monthLabel(monthLabel)
                    .revenue(revenue).salesCount(count)
                    .build());
        }

        // ── Annual chart — all years ─────────────────────────────────────────
        List<DashboardResponse.AnnualRevenueResponse> annualChart = new ArrayList<>();
        List<Object[]> annualData = saleRepository.findAnnualRevenue();
        for (Object[] row : annualData) {
            int        year    = ((Number) row[0]).intValue();
            BigDecimal revenue = (BigDecimal) row[1];
            long       count   = ((Number) row[2]).longValue();
            annualChart.add(DashboardResponse.AnnualRevenueResponse.builder()
                    .year(year).revenue(revenue).salesCount(count)
                    .build());
        }

        return DashboardResponse.builder()
                .dailyRevenue(dailyRevenue)
                .monthlyRevenue(monthlyRevenue)
                .annualRevenue(annualRevenue)
                .dailySalesCount(dailyCount)
                .monthlySalesCount(monthlyCount)
                .annualSalesCount(annualCount)
                .totalProducts(totalProducts)
                .lowStockCount(lowStockCount)
                .totalSuppliers(totalSuppliers)
                .lowStockProducts(lowStockProducts)
                .topSellingProducts(topProducts)
                .recentSales(recentSales)
                .monthlyRevenueChart(monthlyChart)
                .annualRevenueChart(annualChart)
                .build();
    }
}
