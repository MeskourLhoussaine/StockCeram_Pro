package com.stockceram.ui.controller;

import com.stockceram.dto.request.ProductRequest;
import com.stockceram.dto.response.ProductResponse;
import com.stockceram.dto.response.SupplierResponse;
import com.stockceram.entity.Product;
import com.stockceram.service.ProductService;
import com.stockceram.service.SupplierService;
import com.stockceram.ui.util.SessionManager;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Component
@Slf4j
public class ProductsController {

    @Autowired
    private ProductService productService;
    @Autowired
    private SupplierService supplierService;

    @FXML private TableView<ProductResponse> productsTable;
    @FXML private TableColumn<ProductResponse, String> colRef;
    @FXML private TableColumn<ProductResponse, String> colName;
    @FXML private TableColumn<ProductResponse, String> colCategory;
    @FXML private TableColumn<ProductResponse, String> colQty;
    @FXML private TableColumn<ProductResponse, String> colUnit;
    @FXML private TableColumn<ProductResponse, String> colMinAlert;
    @FXML private TableColumn<ProductResponse, String> colPurchasePrice;
    @FXML private TableColumn<ProductResponse, String> colSellingPrice;
    @FXML private TableColumn<ProductResponse, String> colMargin;
    @FXML private TableColumn<ProductResponse, String> colSupplier;
    @FXML private TableColumn<ProductResponse, String> colStatus;
    @FXML private TableColumn<ProductResponse, Void>   colActions;

    @FXML private TextField  searchField;
    @FXML private ComboBox<String> categoryFilter;
    @FXML private ComboBox<String> stockFilter;
    @FXML private Label      totalLabel;
    @FXML private Pagination pagination;
    @FXML private Button     btnAddProduct;

    private static final int PAGE_SIZE = 20;
    private int    currentPage   = 0;
    private String currentSearch = "";
    private boolean paginationListenerAdded = false;

    @FXML
    public void initialize() {
        try {
            setupTable();
            setupFilters();

            // Hide add/delete for CASHIER role
            if (!SessionManager.isAdmin()) {
                if (btnAddProduct != null) btnAddProduct.setVisible(false);
            }

            // Attach pagination listener here (not via FXML attribute)
            if (pagination != null && !paginationListenerAdded) {
                pagination.currentPageIndexProperty().addListener(
                    (obs, oldVal, newVal) -> {
                        currentPage = newVal.intValue();
                        loadProducts();
                    }
                );
                paginationListenerAdded = true;
            }

            loadProducts();

        } catch (Exception e) {
            log.error("Error initializing ProductsController", e);
            showAlert(Alert.AlertType.ERROR, "Erreur d'initialisation",
                      "Impossible d'initialiser la vue Produits: " + e.getMessage());
        }
    }

    private void setupTable() {
        colRef.setCellValueFactory(new PropertyValueFactory<>("reference"));
        colName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colCategory.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getCategoryLabel()));
        colQty.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getQuantityInStock().toPlainString()
                        + " " + d.getValue().getUnitTypeLabel()));
        colUnit.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getUnitTypeLabel()));
        colMinAlert.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getMinimumStockAlert().toPlainString()));
        colPurchasePrice.setCellValueFactory(d ->
                new SimpleStringProperty(String.format("%.2f", d.getValue().getPurchasePrice())));
        colSellingPrice.setCellValueFactory(d ->
                new SimpleStringProperty(String.format("%.2f", d.getValue().getSellingPrice())));
        colMargin.setCellValueFactory(d ->
                new SimpleStringProperty(String.format("%.1f%%", d.getValue().getMargin())));
        colSupplier.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getSupplierName() != null
                                ? d.getValue().getSupplierName() : "—"));

        // Status column — color coded
        colStatus.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().isLowStock() ? "⚠ Stock Faible" : "✓ Normal"));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                setText(item);
                if (item.startsWith("⚠")) {
                    setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
                } else {
                    setStyle("-fx-text-fill: #27ae60;");
                }
            }
        });

        // Row highlighting for low stock
        productsTable.setRowFactory(tv -> new TableRow<>() {
            @Override
            protected void updateItem(ProductResponse item, boolean empty) {
                super.updateItem(item, empty);
                if (item != null && item.isLowStock()) {
                    setStyle("-fx-background-color: #fff5f5;");
                } else {
                    setStyle("");
                }
            }
        });

        // Actions column
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button editBtn   = new Button("✏");
            private final Button deleteBtn = new Button("🗑");
            private final HBox   box       = new HBox(4, editBtn, deleteBtn);

            {
                editBtn.setStyle(
                    "-fx-background-color: #3498db; -fx-text-fill: white; -fx-cursor: hand; -fx-font-size:11px;");
                deleteBtn.setStyle(
                    "-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-cursor: hand; -fx-font-size:11px;");
                deleteBtn.setVisible(SessionManager.isAdmin());

                editBtn.setOnAction(e -> {
                    ProductResponse p = getTableView().getItems().get(getIndex());
                    showProductDialog(p);
                });
                deleteBtn.setOnAction(e -> {
                    ProductResponse p = getTableView().getItems().get(getIndex());
                    confirmAndDelete(p);
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    private void setupFilters() {
        categoryFilter.getItems().add("Toutes les catégories");
        for (Product.Category cat : Product.Category.values()) {
            categoryFilter.getItems().add(cat.getLabel());
        }
        categoryFilter.setValue("Toutes les catégories");

        stockFilter.getItems().addAll("Tout", "Stock Faible", "Stock Normal");
        stockFilter.setValue("Tout");
    }

    @FXML
    public void onSearch() {
        currentSearch = searchField.getText().trim();
        currentPage   = 0;
        if (pagination != null) pagination.setCurrentPageIndex(0);
        loadProducts();
    }

    @FXML
    public void onCategoryFilter() {
        currentPage = 0;
        if (pagination != null) pagination.setCurrentPageIndex(0);
        loadProducts();
    }

    @FXML
    public void onStockFilter() {
        currentPage = 0;
        if (pagination != null) pagination.setCurrentPageIndex(0);
        loadProducts();
    }

    private void loadProducts() {
        // Capture filter values on the UI thread BEFORE launching the background task
        final String  searchVal   = currentSearch;
        final String  categoryVal = categoryFilter != null ? categoryFilter.getValue() : "Toutes les catégories";
        final String  stockVal    = stockFilter    != null ? stockFilter.getValue()    : "Tout";
        final int     page        = currentPage;

        // Resolve the Category enum from the label selected in the ComboBox
        final Product.Category selectedCategory;
        if (categoryVal == null || "Toutes les catégories".equals(categoryVal)) {
            selectedCategory = null;
        } else {
            Product.Category found = null;
            for (Product.Category c : Product.Category.values()) {
                if (c.getLabel().equals(categoryVal)) { found = c; break; }
            }
            selectedCategory = found;
        }

        Task<Page<ProductResponse>> task = new Task<>() {
            @Override
            protected Page<ProductResponse> call() {
                PageRequest pageRequest = PageRequest.of(
                        page, PAGE_SIZE, Sort.by("name").ascending());

                // Priority: text search  >  category filter  >  all
                if (!searchVal.isEmpty()) {
                    // If a category is also selected, filter server-side by category
                    // then apply the text search on top (service-level search already
                    // covers name/reference; we refine client-side by category below).
                    return productService.search(searchVal, pageRequest);
                }
                if (selectedCategory != null) {
                    return productService.findByCategory(selectedCategory, pageRequest);
                }
                return productService.findAll(pageRequest);
            }
        };

        task.setOnSucceeded(e -> Platform.runLater(() -> {
            Page<ProductResponse> pageResult = task.getValue();
            List<ProductResponse> items = new java.util.ArrayList<>(pageResult.getContent());

            // If both text search AND category are active, filter the results by category
            // client-side (avoids adding a combined query for now)
            if (!searchVal.isEmpty() && selectedCategory != null) {
                final Product.Category cat = selectedCategory;
                items = items.stream()
                        .filter(p -> cat.equals(p.getCategory()))
                        .collect(java.util.stream.Collectors.toList());
            }

            // Stock filter (always applied client-side)
            if ("Stock Faible".equals(stockVal)) {
                items = items.stream().filter(ProductResponse::isLowStock)
                        .collect(java.util.stream.Collectors.toList());
            } else if ("Stock Normal".equals(stockVal)) {
                items = items.stream().filter(p -> !p.isLowStock())
                        .collect(java.util.stream.Collectors.toList());
            }

            productsTable.setItems(FXCollections.observableArrayList(items));

            if (pagination != null) {
                pagination.setPageCount(Math.max(1, pageResult.getTotalPages()));
            }
            if (totalLabel != null) {
                totalLabel.setText(items.size() + " produit(s)");
            }
        }));

        task.setOnFailed(e -> {
            log.error("Error loading products", task.getException());
            Platform.runLater(() ->
                showAlert(Alert.AlertType.ERROR, "Erreur",
                          "Impossible de charger les produits: "
                          + task.getException().getMessage()));
        });

        Thread t = new Thread(task);
        t.setDaemon(true);
        t.start();
    }

    @FXML
    public void showAddProductDialog() {
        showProductDialog(null);
    }

    private void showProductDialog(ProductResponse existing) {
        Dialog<ProductRequest> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Nouveau Produit" : "Modifier Produit");
        dialog.setHeaderText(existing == null
                ? "Ajouter un nouveau produit"
                : "Modifier : " + existing.getName());
        dialog.getDialogPane().setPrefWidth(620);

        ButtonType saveButton = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveButton, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        // Fields
        TextField refField           = new TextField(existing != null ? existing.getReference()   : "");
        TextField nameField          = new TextField(existing != null ? existing.getName()         : "");
        TextField purchasePriceField = new TextField(existing != null ? existing.getPurchasePrice().toPlainString() : "0.00");
        TextField sellingPriceField  = new TextField(existing != null ? existing.getSellingPrice().toPlainString()  : "0.00");
        TextField qtyField           = new TextField(existing != null ? existing.getQuantityInStock().toPlainString(): "0");
        TextField minAlertField      = new TextField(existing != null ? existing.getMinimumStockAlert().toPlainString(): "0");
        TextField brandField         = new TextField(existing != null && existing.getBrand()      != null ? existing.getBrand()      : "");
        TextField colorField         = new TextField(existing != null && existing.getColor()      != null ? existing.getColor()      : "");
        TextField dimField           = new TextField(existing != null && existing.getDimensions() != null ? existing.getDimensions() : "");
        TextArea  descArea           = new TextArea (existing != null && existing.getDescription()!= null ? existing.getDescription(): "");
        descArea.setPrefRowCount(2);

        ComboBox<Product.Category> categoryBox = new ComboBox<>(
                FXCollections.observableArrayList(Product.Category.values()));
        categoryBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Product.Category c) { return c == null ? "" : c.getLabel(); }
            @Override public Product.Category fromString(String s) { return null; }
        });
        categoryBox.setMaxWidth(Double.MAX_VALUE);

        ComboBox<Product.UnitType> unitBox = new ComboBox<>(
                FXCollections.observableArrayList(Product.UnitType.values()));
        unitBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Product.UnitType u) { return u == null ? "" : u.getLabel(); }
            @Override public Product.UnitType fromString(String s) { return null; }
        });
        unitBox.setMaxWidth(Double.MAX_VALUE);

        List<SupplierResponse> suppliers = supplierService.findAllActive();
        ComboBox<SupplierResponse> supplierBox = new ComboBox<>(
                FXCollections.observableArrayList(suppliers));
        supplierBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(SupplierResponse s) {
                return s == null ? "" : s.getCode() + " — " + s.getName();
            }
            @Override public SupplierResponse fromString(String s) { return null; }
        });
        supplierBox.setMaxWidth(Double.MAX_VALUE);

        // Pre-fill existing values
        if (existing != null) {
            if (existing.getCategory() != null) categoryBox.setValue(existing.getCategory());
            if (existing.getUnitType()  != null) unitBox.setValue(existing.getUnitType());
            if (existing.getSupplierId() != null) {
                suppliers.stream()
                        .filter(s -> s.getId().equals(existing.getSupplierId()))
                        .findFirst()
                        .ifPresent(supplierBox::setValue);
            }
        }

        // Layout
        int row = 0;
        grid.add(new Label("Référence *"),      0, row); grid.add(refField,           1, row);
        grid.add(new Label("Nom *"),            2, row); grid.add(nameField,          3, row++);
        grid.add(new Label("Catégorie *"),      0, row); grid.add(categoryBox,        1, row);
        grid.add(new Label("Unité *"),          2, row); grid.add(unitBox,            3, row++);
        grid.add(new Label("Prix Achat (MAD)*"),0, row); grid.add(purchasePriceField, 1, row);
        grid.add(new Label("Prix Vente (MAD)*"),2, row); grid.add(sellingPriceField,  3, row++);
        grid.add(new Label("Quantité Stock"),   0, row); grid.add(qtyField,           1, row);
        grid.add(new Label("Alerte Min"),       2, row); grid.add(minAlertField,      3, row++);
        grid.add(new Label("Marque"),           0, row); grid.add(brandField,         1, row);
        grid.add(new Label("Couleur"),          2, row); grid.add(colorField,         3, row++);
        grid.add(new Label("Dimensions"),       0, row); grid.add(dimField,           1, row);
        grid.add(new Label("Fournisseur"),      2, row); grid.add(supplierBox,        3, row++);
        grid.add(new Label("Description"),      0, row); GridPane.setColumnSpan(descArea, 3);
        grid.add(descArea, 1, row);

        // Make columns grow
        for (int i = 1; i <= 3; i += 2) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setHgrow(Priority.ALWAYS);
            cc.setMinWidth(150);
            grid.getColumnConstraints().add(cc);
        }

        dialog.getDialogPane().setContent(new ScrollPane(grid));

        dialog.setResultConverter(btn -> {
            if (btn == saveButton) {
                // Validate required fields
                if (refField.getText().trim().isEmpty() || nameField.getText().trim().isEmpty()
                        || categoryBox.getValue() == null || unitBox.getValue() == null) {
                    showAlert(Alert.AlertType.WARNING, "Champs obligatoires",
                              "Veuillez remplir : Référence, Nom, Catégorie et Unité.");
                    return null;
                }
                try {
                    ProductRequest req = new ProductRequest();
                    req.setReference(refField.getText().trim().toUpperCase());
                    req.setName(nameField.getText().trim());
                    req.setDescription(descArea.getText().trim());
                    req.setCategory(categoryBox.getValue());
                    req.setUnitType(unitBox.getValue());
                    req.setPurchasePrice(new BigDecimal(purchasePriceField.getText().replace(",", ".")));
                    req.setSellingPrice(new BigDecimal(sellingPriceField.getText().replace(",", ".")));
                    req.setQuantityInStock(new BigDecimal(qtyField.getText().replace(",", ".")));
                    req.setMinimumStockAlert(new BigDecimal(minAlertField.getText().replace(",", ".")));
                    req.setBrand(brandField.getText().trim());
                    req.setColor(colorField.getText().trim());
                    req.setDimensions(dimField.getText().trim());
                    if (supplierBox.getValue() != null) {
                        req.setSupplierId(supplierBox.getValue().getId());
                    }
                    req.setActive(true);
                    return req;
                } catch (NumberFormatException ex) {
                    showAlert(Alert.AlertType.ERROR, "Format invalide",
                              "Vérifiez les champs numériques (prix, quantité).");
                    return null;
                }
            }
            return null;
        });

        Optional<ProductRequest> result = dialog.showAndWait();
        result.ifPresent(req -> {
            try {
                if (existing == null) {
                    productService.create(req);
                    showAlert(Alert.AlertType.INFORMATION, "Succès", "Produit créé avec succès ✓");
                } else {
                    productService.update(existing.getId(), req);
                    showAlert(Alert.AlertType.INFORMATION, "Succès", "Produit mis à jour ✓");
                }
                loadProducts();
            } catch (Exception ex) {
                log.error("Error saving product", ex);
                showAlert(Alert.AlertType.ERROR, "Erreur", ex.getMessage());
            }
        });
    }

    @FXML
    public void showStockAdjustDialog() {
        ProductResponse selected = productsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Sélection requise",
                      "Veuillez sélectionner un produit dans la liste.");
            return;
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Ajustement de Stock");
        dialog.setHeaderText("Produit : " + selected.getName()
                + "\nStock actuel : " + selected.getQuantityInStock().toPlainString()
                + " " + selected.getUnitTypeLabel());

        ButtonType applyBtn = new ButtonType("Appliquer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(applyBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        TextField qtyField    = new TextField("0");
        TextField reasonField = new TextField();
        reasonField.setPromptText("Ex: Inventaire, Casse, Réception commande...");
        reasonField.setPrefWidth(300);

        Label previewLabel = new Label();
        previewLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");

        qtyField.textProperty().addListener((obs, old, val) -> {
            try {
                BigDecimal adj = new BigDecimal(val.replace(",", "."));
                BigDecimal after = selected.getQuantityInStock().add(adj);
                if (after.compareTo(BigDecimal.ZERO) < 0) {
                    previewLabel.setText("⚠ Stock insuffisant !");
                    previewLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
                } else {
                    previewLabel.setText("→ Nouveau stock : " + after.toPlainString()
                            + " " + selected.getUnitTypeLabel());
                    previewLabel.setStyle("-fx-text-fill: #27ae60; -fx-font-weight: bold;");
                }
            } catch (NumberFormatException ignored) {
                previewLabel.setText("");
            }
        });

        grid.add(new Label("Ajustement (+/-) :"), 0, 0); grid.add(qtyField,    1, 0);
        grid.add(new Label("Raison :"),           0, 1); grid.add(reasonField,  1, 1);
        grid.add(previewLabel,                    0, 2, 2, 1);

        dialog.getDialogPane().setContent(grid);

        dialog.setResultConverter(btn -> {
            if (btn == applyBtn) {
                try {
                    BigDecimal qty = new BigDecimal(qtyField.getText().replace(",", "."));
                    String reason  = reasonField.getText().trim();
                    if (reason.isEmpty()) reason = "Ajustement manuel";
                    productService.adjustStock(selected.getId(), qty, reason);
                    showAlert(Alert.AlertType.INFORMATION, "Succès",
                              "Stock ajusté avec succès ✓");
                    loadProducts();
                } catch (NumberFormatException ex) {
                    showAlert(Alert.AlertType.ERROR, "Erreur", "Quantité invalide.");
                } catch (Exception ex) {
                    log.error("Stock adjustment error", ex);
                    showAlert(Alert.AlertType.ERROR, "Erreur", ex.getMessage());
                }
            }
            return null;
        });

        dialog.showAndWait();
    }

    private void confirmAndDelete(ProductResponse product) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirmer la suppression");
        confirm.setHeaderText("Supprimer : " + product.getName());
        confirm.setContentText(
                "Cette action désactivera le produit (suppression logique).\n"
                + "L'historique des ventes sera conservé.\n\nContinuer ?");

        confirm.showAndWait().filter(btn -> btn == ButtonType.OK).ifPresent(btn -> {
            try {
                productService.delete(product.getId());
                showAlert(Alert.AlertType.INFORMATION, "Succès", "Produit supprimé ✓");
                loadProducts();
            } catch (Exception ex) {
                log.error("Delete error", ex);
                showAlert(Alert.AlertType.ERROR, "Erreur", ex.getMessage());
            }
        });
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Platform.runLater(() -> {
            Alert alert = new Alert(type);
            alert.setTitle(title);
            alert.setHeaderText(null);
            alert.setContentText(content);
            alert.showAndWait();
        });
    }
}
