package com.stockceram.ui.controller;

import com.stockceram.entity.User;
import com.stockceram.service.ProductService;
import com.stockceram.ui.util.SessionManager;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
@Slf4j
public class MainController {

    @Autowired
    private ProductService productService;

    @FXML private StackPane contentArea;
    @FXML private Label userNameLabel;
    @FXML private Label userRoleLabel;
    @FXML private Label statusLabel;
    @FXML private Label dateTimeLabel;
    @FXML private Label lowStockBadge;
    @FXML private HBox lowStockAlertBox;
    @FXML private VBox adminSection;

    @FXML private Button btnDashboard;
    @FXML private Button btnProducts;
    @FXML private Button btnSales;
    @FXML private Button btnSuppliers;
    @FXML private Button btnCustomers;
    @FXML private Button btnStock;
    @FXML private Button btnUsers;

    private Button activeButton;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    @FXML
    public void initialize() {
        User user = SessionManager.getCurrentUser();
        if (user != null) {
            userNameLabel.setText(user.getFullName());
            userRoleLabel.setText(user.getRole() == User.Role.ADMIN ? "Administrateur" : "Caissier");
        }

        // Hide admin section for CASHIER
        if (!SessionManager.isAdmin()) {
            adminSection.setVisible(false);
            adminSection.setManaged(false);
        }

        // Start clock
        scheduler.scheduleAtFixedRate(() ->
                Platform.runLater(() ->
                        dateTimeLabel.setText(LocalDateTime.now().format(DATETIME_FMT))
                ), 0, 1, TimeUnit.SECONDS
        );

        // Check low stock
        scheduler.scheduleAtFixedRate(this::checkLowStock, 0, 5, TimeUnit.MINUTES);

        // Load dashboard by default
        activeButton = btnDashboard;
        setActiveButton(btnDashboard);
        showDashboard();
    }

    @FXML
    public void showDashboard() {
        setActiveButton(btnDashboard);
        loadView("/fxml/Dashboard.fxml");
        setStatus("Tableau de bord");
    }

    @FXML
    public void showProducts() {
        setActiveButton(btnProducts);
        loadView("/fxml/Products.fxml");
        setStatus("Gestion des produits");
    }

    @FXML
    public void showSales() {
        setActiveButton(btnSales);
        loadView("/fxml/Sales.fxml");
        setStatus("Gestion des ventes");
    }

    @FXML
    public void showSuppliers() {
        setActiveButton(btnSuppliers);
        loadView("/fxml/Suppliers.fxml");
        setStatus("Gestion des fournisseurs");
    }

    @FXML
    public void showCustomers() {
        setActiveButton(btnCustomers);
        loadView("/fxml/Customers.fxml");
        setStatus("Gestion des clients");
    }

    @FXML
    public void showStockMovements() {
        setActiveButton(btnStock);
        loadView("/fxml/StockMovements.fxml");
        setStatus("Mouvements de stock");
    }

    @FXML
    public void showUsers() {
        if (!SessionManager.isAdmin()) return;
        setActiveButton(btnUsers);
        loadView("/fxml/Users.fxml");
        setStatus("Gestion des utilisateurs");
    }

    @FXML
    public void handleLogout() {
        scheduler.shutdown();
        SessionManager.clearSession();

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/Login.fxml"));
            loader.setControllerFactory(
                    clazz -> com.stockceram.StockCeramApplication.getSpringContext().getBean(clazz)
            );
            Node loginRoot = loader.load();

            Stage loginStage = new Stage();
            loginStage.setTitle("StockCeram Pro - Connexion");
            loginStage.setScene(new javafx.scene.Scene((javafx.scene.Parent) loginRoot, 480, 600));
            loginStage.setResizable(false);
            loginStage.centerOnScreen();
            loginStage.getScene().getStylesheets().add(
                    getClass().getResource("/css/main.css").toExternalForm()
            );
            loginStage.show();

            Stage mainStage = (Stage) contentArea.getScene().getWindow();
            mainStage.close();

        } catch (IOException e) {
            log.error("Error during logout", e);
        }
    }

    private void loadView(String fxmlPath) {
        try {
            java.net.URL resource = getClass().getResource(fxmlPath);
            if (resource == null) {
                log.error("FXML resource not found: {}", fxmlPath);
                Label errorLabel = new Label("Vue introuvable: " + fxmlPath + "\nVérifiez que le fichier existe dans resources/fxml/");
                errorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 14px; -fx-padding: 20;");
                contentArea.getChildren().setAll(errorLabel);
                return;
            }
            FXMLLoader loader = new FXMLLoader(resource);
            loader.setControllerFactory(
                    clazz -> com.stockceram.StockCeramApplication.getSpringContext().getBean(clazz)
            );
            Node view = loader.load();
            contentArea.getChildren().setAll(view);
        } catch (IOException e) {
            log.error("Error loading view: {}", fxmlPath, e);
            Label errorLabel = new Label("Erreur lors du chargement de la vue: " + fxmlPath + "\n" + e.getMessage());
            errorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 13px; -fx-padding: 20;");
            contentArea.getChildren().setAll(errorLabel);
        }
    }

    private void setActiveButton(Button button) {
        if (activeButton != null) {
            activeButton.getStyleClass().remove("sidebar-btn-active");
        }
        button.getStyleClass().add("sidebar-btn-active");
        activeButton = button;
    }

    private void setStatus(String message) {
        statusLabel.setText(message);
    }

    private void checkLowStock() {
        try {
            long count = productService.countLowStockProducts();
            Platform.runLater(() -> {
                if (count > 0) {
                    lowStockBadge.setText(count + " produit(s) en stock faible");
                    lowStockAlertBox.setVisible(true);
                } else {
                    lowStockAlertBox.setVisible(false);
                }
            });
        } catch (Exception e) {
            log.warn("Could not check low stock", e);
        }
    }
}
