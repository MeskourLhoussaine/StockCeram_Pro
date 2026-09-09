package com.stockceram.ui.controller;

import com.stockceram.dto.response.DashboardResponse;
import com.stockceram.dto.response.ProductResponse;
import com.stockceram.dto.response.SaleResponse;
import com.stockceram.service.impl.DashboardService;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component("dashboardFxController")
@Slf4j
public class DashboardController {

    @Autowired
    private DashboardService dashboardService;

    @FXML private Label dailyRevenueLabel;
    @FXML private Label dailySalesLabel;
    @FXML private Label monthlyRevenueLabel;
    @FXML private Label monthlySalesLabel;
    @FXML private Label totalProductsLabel;
    @FXML private Label lowStockLabel;
    @FXML private Label totalSuppliersLabel;
    @FXML private BarChart<String, Number> revenueChart;

    @FXML private TableView<ProductResponse> lowStockTable;
    @FXML private TableColumn<ProductResponse, String> colLowStockRef;
    @FXML private TableColumn<ProductResponse, String> colLowStockName;
    @FXML private TableColumn<ProductResponse, String> colLowStockQty;
    @FXML private TableColumn<ProductResponse, String> colLowStockMin;

    @FXML private TableView<DashboardResponse.TopProductResponse> topProductsTable;
    @FXML private TableColumn<DashboardResponse.TopProductResponse, String> colTopRef;
    @FXML private TableColumn<DashboardResponse.TopProductResponse, String> colTopName;
    @FXML private TableColumn<DashboardResponse.TopProductResponse, String> colTopSold;
    @FXML private TableColumn<DashboardResponse.TopProductResponse, String> colTopRevenue;

    @FXML private TableView<SaleResponse> recentSalesTable;
    @FXML private TableColumn<SaleResponse, String> colSaleNum;
    @FXML private TableColumn<SaleResponse, String> colSaleDate;
    @FXML private TableColumn<SaleResponse, String> colSaleCashier;
    @FXML private TableColumn<SaleResponse, String> colSaleTotal;

    private static final NumberFormat CURRENCY_FMT = NumberFormat.getInstance(Locale.FRANCE);
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @FXML
    public void initialize() {
        setupTables();
        loadData();
    }

    @FXML
    public void refresh() {
        loadData();
    }

    private void setupTables() {
        // Low stock table
        colLowStockRef.setCellValueFactory(new PropertyValueFactory<>("reference"));
        colLowStockName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colLowStockQty.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(
                        data.getValue().getQuantityInStock().toPlainString()
                                + " " + data.getValue().getUnitTypeLabel()
                )
        );
        colLowStockMin.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(
                        data.getValue().getMinimumStockAlert().toPlainString()
                )
        );

        // Top products table
        colTopRef.setCellValueFactory(new PropertyValueFactory<>("productReference"));
        colTopName.setCellValueFactory(new PropertyValueFactory<>("productName"));
        colTopSold.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(
                        data.getValue().getTotalSold().toPlainString()
                )
        );
        colTopRevenue.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(
                        formatCurrency(data.getValue().getRevenue().doubleValue())
                )
        );

        // Recent sales table
        colSaleNum.setCellValueFactory(new PropertyValueFactory<>("invoiceNumber"));
        colSaleDate.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(
                        data.getValue().getSaleDate().format(DT_FMT)
                )
        );
        colSaleCashier.setCellValueFactory(new PropertyValueFactory<>("cashierName"));
        colSaleTotal.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(
                        formatCurrency(data.getValue().getTotalAmount().doubleValue())
                )
        );
    }

    private void loadData() {
        Task<DashboardResponse> task = new Task<>() {
            @Override
            protected DashboardResponse call() {
                return dashboardService.getDashboardData();
            }
        };

        task.setOnSucceeded(e -> Platform.runLater(() -> updateUI(task.getValue())));
        task.setOnFailed(e -> log.error("Dashboard load error", task.getException()));

        Thread t = new Thread(task);
        t.setDaemon(true);
        t.start();
    }

    private void updateUI(DashboardResponse data) {
        // KPI Cards
        dailyRevenueLabel.setText(formatCurrency(data.getDailyRevenue().doubleValue()));
        dailySalesLabel.setText(data.getDailySalesCount() + " ventes");
        monthlyRevenueLabel.setText(formatCurrency(data.getMonthlyRevenue().doubleValue()));
        monthlySalesLabel.setText(data.getMonthlySalesCount() + " ventes");
        totalProductsLabel.setText(String.valueOf(data.getTotalProducts()));
        lowStockLabel.setText(data.getLowStockCount() + " en stock faible");
        totalSuppliersLabel.setText(String.valueOf(data.getTotalSuppliers()));

        if (data.getLowStockCount() > 0) {
            lowStockLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
        }

        // Bar chart - monthly revenue
        revenueChart.getData().clear();
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("CA Mensuel (MAD)");
        if (data.getMonthlyRevenueChart() != null) {
            for (DashboardResponse.MonthlyRevenueResponse m : data.getMonthlyRevenueChart()) {
                series.getData().add(new XYChart.Data<>(m.getMonthLabel(), m.getRevenue()));
            }
        }
        revenueChart.getData().add(series);

        // Low stock table
        ObservableList<ProductResponse> lowStockItems =
                FXCollections.observableArrayList(data.getLowStockProducts());
        lowStockTable.setItems(lowStockItems);

        // Top products
        ObservableList<DashboardResponse.TopProductResponse> topItems =
                FXCollections.observableArrayList(data.getTopSellingProducts());
        topProductsTable.setItems(topItems);

        // Recent sales
        ObservableList<SaleResponse> recentItems =
                FXCollections.observableArrayList(data.getRecentSales());
        recentSalesTable.setItems(recentItems);
    }

    private String formatCurrency(double value) {
        return String.format("%,.2f MAD", value);
    }
}
