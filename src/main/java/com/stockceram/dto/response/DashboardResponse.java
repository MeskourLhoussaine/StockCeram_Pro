package com.stockceram.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardResponse {

    // ── KPIs ──────────────────────────────────────────────────────────────────
    private BigDecimal dailyRevenue;
    private BigDecimal monthlyRevenue;
    private BigDecimal annualRevenue;

    private long dailySalesCount;
    private long monthlySalesCount;
    private long annualSalesCount;

    private long totalProducts;
    private long lowStockCount;
    private long totalSuppliers;

    // ── Tables ────────────────────────────────────────────────────────────────
    private List<ProductResponse>      lowStockProducts;
    private List<TopProductResponse>   topSellingProducts;
    private List<SaleResponse>         recentSales;

    // ── Charts ────────────────────────────────────────────────────────────────
    /** Last 12 months, ordered chronologically (for the monthly bar chart). */
    private List<MonthlyRevenueResponse> monthlyRevenueChart;

    /** All years with revenue totals (for the annual bar chart). */
    private List<AnnualRevenueResponse>  annualRevenueChart;

    // ── Inner DTOs ────────────────────────────────────────────────────────────

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TopProductResponse {
        private Long       productId;
        private String     productName;
        private String     productReference;
        private BigDecimal totalSold;
        private BigDecimal revenue;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class MonthlyRevenueResponse {
        private int        year;
        private int        month;
        private String     monthLabel;   // e.g. "mars 2026"
        private BigDecimal revenue;
        private long       salesCount;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AnnualRevenueResponse {
        private int        year;
        private BigDecimal revenue;
        private long       salesCount;
    }
}
