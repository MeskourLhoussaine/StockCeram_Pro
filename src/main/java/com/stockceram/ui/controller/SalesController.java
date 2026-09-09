package com.stockceram.ui.controller;

import com.stockceram.dto.request.CustomerRequest;
import com.stockceram.dto.request.SaleRequest;
import com.stockceram.dto.response.CustomerResponse;
import com.stockceram.dto.response.ProductResponse;
import com.stockceram.dto.response.SaleResponse;
import com.stockceram.entity.Sale;
import com.stockceram.service.CustomerService;
import com.stockceram.service.ProductService;
import com.stockceram.service.SaleService;
import com.stockceram.ui.util.SessionManager;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
@Slf4j
public class SalesController {

    @Autowired private SaleService saleService;
    @Autowired private ProductService productService;
    @Autowired private CustomerService customerService;

    // ── Table ──────────────────────────────────────────────────────────────────
    @FXML private TableView<SaleResponse> salesTable;
    @FXML private TableColumn<SaleResponse, String> colInvoice;
    @FXML private TableColumn<SaleResponse, String> colDate;
    @FXML private TableColumn<SaleResponse, String> colCashier;
    @FXML private TableColumn<SaleResponse, String> colClient;
    @FXML private TableColumn<SaleResponse, String> colTotal;
    @FXML private TableColumn<SaleResponse, String> colPayment;
    @FXML private TableColumn<SaleResponse, String> colStatus;
    @FXML private TableColumn<SaleResponse, Void>   colActions;
    @FXML private TextField   searchInvoice;
    @FXML private DatePicker  fromDate;
    @FXML private DatePicker  toDate;
    @FXML private Label       totalSalesLabel;
    @FXML private Label       totalRevenueLabel;
    @FXML private Pagination  pagination;

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int PAGE_SIZE = 20;
    private int currentPage = 0;

    // ── Cart state (shared across dialog lifecycle) ────────────────────────────
    private final ObservableList<CartItem> cartItems = FXCollections.observableArrayList();

    // ── Inner cart model ───────────────────────────────────────────────────────
    private static class CartItem {
        final ProductResponse product;
        BigDecimal quantity;
        BigDecimal unitPrice;   // price actually charged
        BigDecimal lineTotal;

        // JavaFX observable properties so TableView refreshes automatically
        final javafx.beans.property.SimpleStringProperty descProp;
        final javafx.beans.property.SimpleStringProperty qtyProp;
        final javafx.beans.property.SimpleStringProperty priceProp;
        final javafx.beans.property.SimpleStringProperty totalProp;

        CartItem(ProductResponse p, BigDecimal qty, BigDecimal price) {
            this.product   = p;
            this.quantity  = qty;
            this.unitPrice = price;
            this.lineTotal = price.multiply(qty).setScale(2, RoundingMode.HALF_UP);
            this.descProp  = new javafx.beans.property.SimpleStringProperty(
                    p.getName() + " (" + p.getReference() + ")");
            this.qtyProp   = new javafx.beans.property.SimpleStringProperty(qty.toPlainString());
            this.priceProp = new javafx.beans.property.SimpleStringProperty(
                    String.format("%.2f MAD", price));
            this.totalProp = new javafx.beans.property.SimpleStringProperty(
                    String.format("%.2f MAD", this.lineTotal));
        }

        String getDescription() {
            return product.getName() + " (" + product.getReference() + ")";
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Initialise
    // ══════════════════════════════════════════════════════════════════════════

    @FXML
    public void initialize() {
        setupTable();
        loadSales();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Table setup
    // ══════════════════════════════════════════════════════════════════════════

    private void setupTable() {
        colInvoice.setCellValueFactory(new PropertyValueFactory<>("invoiceNumber"));
        colDate.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getSaleDate().format(DT_FMT)));
        colCashier.setCellValueFactory(new PropertyValueFactory<>("cashierName"));
        colClient.setCellValueFactory(d -> {
            SaleResponse s = d.getValue();
            String name = s.getCustomerName() != null ? s.getCustomerName()
                    : (s.getClientName() != null ? s.getClientName() : "—");
            return new SimpleStringProperty(name);
        });
        colTotal.setCellValueFactory(d -> new SimpleStringProperty(
                String.format("%.2f MAD", d.getValue().getTotalAmount())));
        colPayment.setCellValueFactory(new PropertyValueFactory<>("paymentMethodLabel"));

        // Status column with colour
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setText(null); setStyle(""); return;
                }
                Sale.SaleStatus st = getTableRow().getItem().getStatus();
                BigDecimal rem     = getTableRow().getItem().getRemainingAmount();
                if (st == Sale.SaleStatus.CANCELLED) {
                    setText("✗ Annulée"); setStyle("-fx-text-fill:#e74c3c;");
                } else if (st == Sale.SaleStatus.REFUNDED) {
                    setText("↩ Remboursée"); setStyle("-fx-text-fill:#f39c12;");
                } else if (rem != null && rem.compareTo(BigDecimal.ZERO) > 0) {
                    setText(String.format("⚠ Crédit (%.0f MAD)", rem));
                    setStyle("-fx-text-fill:#e67e22; -fx-font-weight:bold;");
                } else {
                    setText("✓ Complétée"); setStyle("-fx-text-fill:#27ae60;");
                }
            }
        });

        // Actions column
        colActions.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null); return;
                }
                SaleResponse s = getTableRow().getItem();
                HBox box = buildActionBox(s);
                setGraphic(box);
            }
        });
    }

    private HBox buildActionBox(SaleResponse s) {
        Button pdfBtn = styledButton("📄 PDF", "#1a73e8");
        pdfBtn.setOnAction(e -> downloadPdf(s));

        Button cancelBtn = styledButton("✗ Annuler", "#e74c3c");
        cancelBtn.setVisible(SessionManager.isAdmin());
        cancelBtn.setOnAction(e -> confirmCancel(s));

        HBox box = new HBox(6, pdfBtn, cancelBtn);

        // Show credit-pay button only when there is an outstanding balance
        if (s.getPaymentMethod() == Sale.PaymentMethod.CREDIT
                && s.getRemainingAmount() != null
                && s.getRemainingAmount().compareTo(BigDecimal.ZERO) > 0) {
            Button payBtn = styledButton(
                    String.format("💳 Payer (%.2f MAD)", s.getRemainingAmount()), "#e67e22");
            payBtn.setOnAction(e -> showCreditPaymentDialog(s));
            box.getChildren().add(payBtn);
        }
        return box;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Load sales
    // ══════════════════════════════════════════════════════════════════════════

    @FXML public void onSearch()     { loadSales(); }
    @FXML public void filterByDate() { loadSales(); }

    private void loadSales() {
        Task<Page<SaleResponse>> task = new Task<>() {
            @Override protected Page<SaleResponse> call() {
                return saleService.findAll(PageRequest.of(
                        currentPage, PAGE_SIZE, Sort.by("saleDate").descending()));
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            Page<SaleResponse> page = task.getValue();
            salesTable.setItems(FXCollections.observableArrayList(page.getContent()));
            pagination.setPageCount(Math.max(1, page.getTotalPages()));
            totalSalesLabel.setText(page.getTotalElements() + " vente(s)");
            double rev = page.getContent().stream()
                    .filter(s -> s.getStatus() == Sale.SaleStatus.COMPLETED
                              || s.getStatus() == Sale.SaleStatus.REFUNDED)
                    .mapToDouble(s -> s.getTotalAmount().doubleValue()).sum();
            totalRevenueLabel.setText(String.format("%.2f MAD", rev));
        }));
        task.setOnFailed(e -> log.error("Error loading sales", task.getException()));
        new Thread(task).start();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  NEW SALE DIALOG
    // ══════════════════════════════════════════════════════════════════════════

    @FXML
    public void showNewSaleDialog() {
        cartItems.clear();

        Dialog<SaleRequest> dialog = new Dialog<>();
        dialog.setTitle("Nouvelle Vente");
        dialog.setHeaderText(null);
        dialog.getDialogPane().setPrefWidth(820);
        dialog.getDialogPane().setPrefHeight(700);

        ButtonType validateBtn = new ButtonType("✔ Valider la Vente", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(validateBtn, ButtonType.CANCEL);

        // ── Root layout ────────────────────────────────────────────────────────
        VBox root = new VBox(14);
        root.setPadding(new Insets(16));

        // ┌─ SECTION 1 : Client ───────────────────────────────────────────────┐
        TitledPane clientPane = new TitledPane();
        clientPane.setText("👤 Client");
        clientPane.setCollapsible(false);

        VBox clientContent = new VBox(10);
        clientContent.setPadding(new Insets(10));

        // Search field + results list
        TextField clientSearchField = new TextField();
        clientSearchField.setPromptText("Rechercher un client par nom ou téléphone…");

        ListView<CustomerResponse> clientListView = new ListView<>();
        clientListView.setPrefHeight(130);
        clientListView.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(CustomerResponse c, boolean empty) {
                super.updateItem(c, empty);
                if (empty || c == null) { setText(null); return; }
                String debt = c.getTotalDebt() != null && c.getTotalDebt().compareTo(BigDecimal.ZERO) > 0
                        ? "  ⚠ Dette: " + String.format("%.2f", c.getTotalDebt()) + " MAD" : "";
                String margin = c.getDefaultMarginPercent() != null
                        ? "  [Marge: " + c.getDefaultMarginPercent() + "%]" : "";
                setText(c.getName() + " — " + (c.getPhone() != null ? c.getPhone() : "—") + margin + debt);
            }
        });

        // Debt indicator label (shown when a client with debt is selected)
        Label debtLabel = new Label();
        debtLabel.setStyle("-fx-text-fill:#e74c3c; -fx-font-weight:bold;");

        // Margin override field
        TextField marginOverrideField = new TextField();
        marginOverrideField.setPromptText("Marge personnalisée % (laisser vide = marge du client)");
        marginOverrideField.setPrefWidth(280);

        // Selected customer state
        final CustomerResponse[] selectedCustomer = {null};

        // Load all clients initially
        Task<List<CustomerResponse>> loadCustomers = new Task<>() {
            @Override protected List<CustomerResponse> call() {
                return customerService.findAll();
            }
        };
        loadCustomers.setOnSucceeded(e -> Platform.runLater(() ->
                clientListView.setItems(FXCollections.observableArrayList(loadCustomers.getValue()))));
        new Thread(loadCustomers).start();

        // Live search
        clientSearchField.textProperty().addListener((obs, o, query) -> {
            if (query == null || query.isBlank()) {
                Task<List<CustomerResponse>> t = new Task<>() {
                    @Override protected List<CustomerResponse> call() { return customerService.findAll(); }
                };
                t.setOnSucceeded(e -> Platform.runLater(() ->
                        clientListView.setItems(FXCollections.observableArrayList(t.getValue()))));
                new Thread(t).start();
            } else {
                Task<Page<CustomerResponse>> t = new Task<>() {
                    @Override protected Page<CustomerResponse> call() {
                        return customerService.search(query, PageRequest.of(0, 50));
                    }
                };
                t.setOnSucceeded(e -> Platform.runLater(() ->
                        clientListView.setItems(FXCollections.observableArrayList(t.getValue().getContent()))));
                new Thread(t).start();
            }
        });

        // On selection
        clientListView.getSelectionModel().selectedItemProperty().addListener((obs, old, c) -> {
            selectedCustomer[0] = c;
            if (c == null) { debtLabel.setText(""); return; }
            if (c.getTotalDebt() != null && c.getTotalDebt().compareTo(BigDecimal.ZERO) > 0) {
                debtLabel.setText("⚠ Ce client a une dette en cours de " +
                        String.format("%.2f", c.getTotalDebt()) + " MAD");
            } else {
                debtLabel.setText("");
            }
            if (c.getDefaultMarginPercent() != null) {
                marginOverrideField.setPromptText("Marge client: " + c.getDefaultMarginPercent() + "% (remplacer si nécessaire)");
            } else {
                marginOverrideField.setPromptText("Aucune marge définie — saisir si nécessaire");
            }
        });

        // Register new client button
        Button registerClientBtn = styledButton("+ Nouveau Client", "#27ae60");
        registerClientBtn.setOnAction(e -> {
            CustomerResponse newC = showRegisterClientDialog();
            if (newC != null) {
                // Reload list and select new client
                Task<List<CustomerResponse>> t = new Task<>() {
                    @Override protected List<CustomerResponse> call() { return customerService.findAll(); }
                };
                t.setOnSucceeded(ev -> Platform.runLater(() -> {
                    ObservableList<CustomerResponse> list = FXCollections.observableArrayList(t.getValue());
                    clientListView.setItems(list);
                    clientListView.getSelectionModel().select(newC);
                    // scroll to it
                    list.stream().filter(x -> x.getId().equals(newC.getId())).findFirst()
                            .ifPresent(x -> clientListView.scrollTo(x));
                }));
                new Thread(t).start();
            }
        });

        HBox clientSearchRow = new HBox(8, clientSearchField, registerClientBtn);
        HBox.setHgrow(clientSearchField, Priority.ALWAYS);
        clientContent.getChildren().addAll(clientSearchRow, clientListView, debtLabel,
                new HBox(8, new Label("Marge :"), marginOverrideField));
        clientPane.setContent(clientContent);

        // ┌─ SECTION 2 : Produits ─────────────────────────────────────────────┐
        TitledPane productsPane = new TitledPane();
        productsPane.setText("📦 Articles");
        productsPane.setCollapsible(false);

        VBox productsContent = new VBox(10);
        productsContent.setPadding(new Insets(10));

        // ── Recherche produit : TextField + ListView séparé (plus fiable que ComboBox éditable)
        final ObservableList<ProductResponse> allProducts = FXCollections.observableArrayList();
        final ProductResponse[] selectedProduct = {null};

        // Déclarer pricePreviewLabel EN PREMIER car les listeners en dépendent
        final Label[] pricePreviewLabel = {new Label("Prix: —")};
        pricePreviewLabel[0].setStyle("-fx-font-weight:bold; -fx-text-fill:#1a73e8;");

        TextField productSearchField = new TextField();
        productSearchField.setPromptText("🔍 Référence ou nom du produit…");
        productSearchField.setPrefWidth(300);

        ListView<ProductResponse> productListView = new ListView<>();
        productListView.setPrefHeight(120);
        productListView.setVisible(false);
        productListView.setManaged(false);
        productListView.setCellFactory(lv -> new ListCell<>() {
            @Override protected void updateItem(ProductResponse p, boolean empty) {
                super.updateItem(p, empty);
                if (empty || p == null) { setText(null); return; }
                BigDecimal stock = p.getQuantityInStock();
                String stockStr = stock.stripTrailingZeros().scale() <= 0
                        ? stock.toBigInteger().toString() : stock.toPlainString();
                setText(p.getReference() + " — " + p.getName()
                        + "   [📦 " + stockStr + " " + p.getUnitTypeLabel() + "]");
            }
        });

        // Charger tous les produits en arrière-plan
        Task<List<ProductResponse>> loadAllProducts = new Task<>() {
            @Override protected List<ProductResponse> call() throws Exception {
                List<ProductResponse> result = new ArrayList<>();
                int pg = 0;
                Page<ProductResponse> page;
                do {
                    page = productService.findAll(
                            PageRequest.of(pg++, 200, Sort.by("reference").ascending()));
                    result.addAll(page.getContent());
                } while (!page.isLast());
                return result;
            }
        };
        loadAllProducts.setOnSucceeded(e -> Platform.runLater(() -> {
            allProducts.setAll(loadAllProducts.getValue());
            productListView.setItems(allProducts);
        }));
        loadAllProducts.setOnFailed(e ->
                log.error("Erreur chargement produits", loadAllProducts.getException()));
        new Thread(loadAllProducts).start();

        // Filtrage en temps réel
        productSearchField.textProperty().addListener((obs, oldVal, typed) -> {
            if (selectedProduct[0] != null
                    && !typed.equals(selectedProduct[0].getReference() + " — " + selectedProduct[0].getName())) {
                selectedProduct[0] = null;
                pricePreviewLabel[0].setText("Prix: —");
                pricePreviewLabel[0].setStyle("-fx-font-weight:bold; -fx-text-fill:#1a73e8;");
            }
            String lower = typed == null ? "" : typed.trim().toLowerCase();
            if (lower.isEmpty()) {
                productListView.setItems(allProducts);
            } else {
                productListView.setItems(FXCollections.observableArrayList(
                        allProducts.stream()
                                .filter(p -> p.getReference().toLowerCase().contains(lower)
                                        || p.getName().toLowerCase().contains(lower))
                                .collect(java.util.stream.Collectors.toList())));
            }
            boolean show = !productListView.getItems().isEmpty() && typed != null && !typed.isBlank();
            productListView.setVisible(show);
            productListView.setManaged(show);
        });

        // Sélection dans la ListView
        productListView.getSelectionModel().selectedItemProperty().addListener((obs, old, p) -> {
            if (p == null) return;
            selectedProduct[0] = p;
            productSearchField.setText(p.getReference() + " — " + p.getName());
            productListView.setVisible(false);
            productListView.setManaged(false);
            BigDecimal price = computePrice(p, selectedCustomer[0], marginOverrideField.getText());
            BigDecimal stock = p.getQuantityInStock();
            String stockStr = stock.stripTrailingZeros().scale() <= 0
                    ? stock.toBigInteger().toString() : stock.toPlainString();
            pricePreviewLabel[0].setStyle("-fx-font-weight:bold; -fx-text-fill:#1a73e8;");
            pricePreviewLabel[0].setText(String.format("Prix: %.2f MAD  |  📦 Stock: %s %s",
                    price, stockStr, p.getUnitTypeLabel()));
        });

        TextField qtyField = new TextField("1");
        qtyField.setPrefWidth(70);
        qtyField.setPromptText("Qté");

        Button addProductBtn = styledButton("+ Ajouter", "#1a73e8");
        Label productStatusLabel = new Label();

        // Cart table
        TableView<CartItem> cartTable = new TableView<>(cartItems);
        cartTable.setPrefHeight(160);
        cartTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<CartItem, String> cartColProduct = new TableColumn<>("Produit");
        cartColProduct.setCellValueFactory(d -> d.getValue().descProp);

        TableColumn<CartItem, String> cartColQty = new TableColumn<>("Qté");
        cartColQty.setCellValueFactory(d -> d.getValue().qtyProp);
        cartColQty.setPrefWidth(70);

        TableColumn<CartItem, String> cartColPrice = new TableColumn<>("P.U.");
        cartColPrice.setCellValueFactory(d -> d.getValue().priceProp);
        cartColPrice.setPrefWidth(100);

        TableColumn<CartItem, String> cartColTotal = new TableColumn<>("Total");
        cartColTotal.setCellValueFactory(d -> d.getValue().totalProp);
        cartColTotal.setPrefWidth(100);

        TableColumn<CartItem, Void> cartColRemove = new TableColumn<>("");
        cartColRemove.setPrefWidth(55);
        cartColRemove.setCellFactory(c -> new TableCell<>() {
            private final Button btn = styledButton("✕", "#e74c3c");
            {
                btn.setOnAction(e -> {
                    int idx = getIndex();
                    if (idx >= 0 && idx < cartItems.size()) {
                        cartItems.remove(idx);
                    }
                });
            }
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                setGraphic(empty ? null : btn);
            }
        });

        cartTable.getColumns().addAll(cartColProduct, cartColQty, cartColPrice, cartColTotal, cartColRemove);

        // Running total label
        Label cartTotalLabel = new Label("Sous-total: 0.00 MAD");
        cartTotalLabel.setFont(Font.font(null, FontWeight.BOLD, 13));
        cartItems.addListener((javafx.collections.ListChangeListener<CartItem>) change ->
                updateCartTotal(cartTotalLabel));

        // Ajouter au panier — utilise selectedProduct fixé par la ListView
        Runnable doAddProduct = () -> {
            ProductResponse prod = selectedProduct[0];

            // Fallback : si rien sélectionné mais texte saisi, chercher correspondance exacte
            if (prod == null) {
                String typed = productSearchField.getText().trim();
                if (typed.isEmpty()) {
                    productStatusLabel.setStyle("-fx-text-fill:#e74c3c;");
                    productStatusLabel.setText("❌ Sélectionnez un produit dans la liste");
                    return;
                }
                String lower = typed.toLowerCase();
                prod = allProducts.stream()
                        .filter(p -> p.getReference().toLowerCase().contains(lower)
                                || p.getName().toLowerCase().contains(lower))
                        .findFirst().orElse(null);
                if (prod == null) {
                    productStatusLabel.setStyle("-fx-text-fill:#e74c3c;");
                    productStatusLabel.setText("❌ Produit introuvable : " + typed);
                    return;
                }
            }

            // Valider la quantité
            BigDecimal qtyVal;
            try {
                qtyVal = new BigDecimal(qtyField.getText().trim().replace(",", "."));
                if (qtyVal.compareTo(BigDecimal.ZERO) <= 0) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                productStatusLabel.setStyle("-fx-text-fill:#e74c3c;");
                productStatusLabel.setText("❌ Quantité invalide");
                return;
            }

            // Vérifier le stock
            if (prod.getQuantityInStock().compareTo(qtyVal) < 0) {
                String stockStr = prod.getQuantityInStock().stripTrailingZeros().scale() <= 0
                        ? prod.getQuantityInStock().toBigInteger().toString()
                        : prod.getQuantityInStock().toPlainString();
                productStatusLabel.setStyle("-fx-text-fill:#e74c3c;");
                productStatusLabel.setText(String.format(
                        "❌ Stock insuffisant — disponible: %s %s", stockStr, prod.getUnitTypeLabel()));
                return;
            }

            BigDecimal price = computePrice(prod, selectedCustomer[0], marginOverrideField.getText());
            cartItems.add(new CartItem(prod, qtyVal, price));
            cartTable.refresh();

            productStatusLabel.setStyle("-fx-text-fill:#27ae60;");
            productStatusLabel.setText("✅ Ajouté : " + prod.getName()
                    + "  ×" + qtyVal.toPlainString()
                    + "  @ " + String.format("%.2f MAD", price));

            // Réinitialiser
            selectedProduct[0] = null;
            productSearchField.clear();
            productListView.setItems(allProducts);
            productListView.getSelectionModel().clearSelection();
            productListView.setVisible(false);
            productListView.setManaged(false);
            qtyField.setText("1");
            pricePreviewLabel[0].setText("Prix: —");
            pricePreviewLabel[0].setStyle("-fx-font-weight:bold; -fx-text-fill:#1a73e8;");
            productSearchField.requestFocus();
        };

        addProductBtn.setOnAction(e -> doAddProduct.run());
        qtyField.setOnAction(e -> doAddProduct.run());
        productSearchField.setOnAction(e -> {
            // Entrée dans le champ : auto-sélectionner le premier résultat
            if (selectedProduct[0] == null && !productListView.getItems().isEmpty()) {
                productListView.getSelectionModel().select(0);
            }
            doAddProduct.run();
        });

        // Bouton Max
        Button maxQtyBtn = styledButton("Max", "#7f8c8d");
        maxQtyBtn.setTooltip(new Tooltip("Utiliser tout le stock disponible"));
        maxQtyBtn.setOnAction(e -> {
            if (selectedProduct[0] != null) {
                BigDecimal stock = selectedProduct[0].getQuantityInStock();
                qtyField.setText(stock.stripTrailingZeros().scale() <= 0
                        ? stock.toBigInteger().toString() : stock.toPlainString());
            }
        });

        HBox addProductRow = new HBox(8, productSearchField, qtyField, maxQtyBtn, pricePreviewLabel[0], addProductBtn);
        addProductRow.setAlignment(Pos.CENTER_LEFT);
        productsContent.getChildren().addAll(addProductRow, productListView, productStatusLabel, cartTable, cartTotalLabel);
        productsPane.setContent(productsContent);

        // ┌─ SECTION 3 : Paiement ─────────────────────────────────────────────┐
        TitledPane paymentPane = new TitledPane();
        paymentPane.setText("💰 Paiement");
        paymentPane.setCollapsible(false);

        GridPane payGrid = new GridPane();
        payGrid.setHgap(12); payGrid.setVgap(10);
        payGrid.setPadding(new Insets(10));

        ComboBox<Sale.PaymentMethod> paymentMethodBox = new ComboBox<>(
                FXCollections.observableArrayList(Sale.PaymentMethod.values()));
        paymentMethodBox.setValue(Sale.PaymentMethod.CASH);
        paymentMethodBox.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Sale.PaymentMethod m) { return m == null ? "" : m.getLabel(); }
            @Override public Sale.PaymentMethod fromString(String s) { return null; }
        });

        TextField amountPaidField  = new TextField("0.00");
        TextField discountField    = new TextField("0");
        Label     remainingLabel   = new Label("");
        remainingLabel.setStyle("-fx-text-fill:#e74c3c; -fx-font-weight:bold; -fx-font-size:13px;");

        // Live remaining calculation
        Runnable updateRemaining = () -> {
            if (paymentMethodBox.getValue() != Sale.PaymentMethod.CREDIT) {
                remainingLabel.setText(""); return;
            }
            try {
                BigDecimal total = cartItems.stream()
                        .map(ci -> ci.lineTotal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal disc = new BigDecimal(discountField.getText().trim().isEmpty() ? "0" : discountField.getText().trim());
                BigDecimal afterDisc = total.multiply(BigDecimal.ONE.subtract(disc.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP)));
                BigDecimal tax = afterDisc.multiply(new BigDecimal("0.20"));
                BigDecimal totalTTC = afterDisc.add(tax);
                BigDecimal paid = new BigDecimal(amountPaidField.getText().trim().isEmpty() ? "0" : amountPaidField.getText().trim());
                BigDecimal remaining = totalTTC.subtract(paid).max(BigDecimal.ZERO);
                if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                    remainingLabel.setText(String.format("⚠ Reste à payer: %.2f MAD", remaining));
                } else {
                    remainingLabel.setText("✅ Entièrement réglé");
                }
            } catch (NumberFormatException ignore) { remainingLabel.setText(""); }
        };

        amountPaidField.textProperty().addListener((o, a, b) -> updateRemaining.run());
        discountField.textProperty().addListener((o, a, b) -> updateRemaining.run());
        paymentMethodBox.valueProperty().addListener((o, a, b) -> updateRemaining.run());
        cartItems.addListener((javafx.collections.ListChangeListener<CartItem>) c -> updateRemaining.run());

        payGrid.add(new Label("Mode de paiement:"), 0, 0); payGrid.add(paymentMethodBox, 1, 0);
        payGrid.add(new Label("Montant reçu (MAD):"), 0, 1); payGrid.add(amountPaidField, 1, 1);
        payGrid.add(new Label("Remise (%):"), 0, 2);        payGrid.add(discountField, 1, 2);
        payGrid.add(remainingLabel, 0, 3, 2, 1);

        paymentPane.setContent(payGrid);

        root.getChildren().addAll(clientPane, productsPane, paymentPane);
        ScrollPane scroll = new ScrollPane(root);
        scroll.setFitToWidth(true);
        dialog.getDialogPane().setContent(scroll);

        // ── Result converter ──────────────────────────────────────────────────
        Label validationError = new Label();
        validationError.setStyle("-fx-text-fill:red;");

        dialog.setResultConverter(btn -> {
            if (btn != validateBtn) return null;
            if (cartItems.isEmpty()) {
                showError("Ajoutez au moins un article au panier.");
                return null;
            }
            SaleRequest req = new SaleRequest();
            if (selectedCustomer[0] != null) {
                req.setCustomerId(selectedCustomer[0].getId());
            }
            List<SaleRequest.SaleItemRequest> items = new ArrayList<>();
            for (CartItem ci : cartItems) {
                SaleRequest.SaleItemRequest ir = new SaleRequest.SaleItemRequest();
                ir.setProductId(ci.product.getId());
                ir.setQuantity(ci.quantity);
                ir.setUnitPrice(ci.unitPrice);
                ir.setDiscountPercent(BigDecimal.ZERO);
                items.add(ir);
            }
            req.setItems(items);
            req.setPaymentMethod(paymentMethodBox.getValue());
            try {
                req.setAmountPaid(new BigDecimal(amountPaidField.getText().isEmpty() ? "0" : amountPaidField.getText()));
                req.setDiscountPercent(new BigDecimal(discountField.getText().isEmpty() ? "0" : discountField.getText()));
            } catch (NumberFormatException ex) {
                showError("Montant ou remise invalide."); return null;
            }
            req.setTaxPercent(new BigDecimal("20.00"));
            return req;
        });

        Optional<SaleRequest> result = dialog.showAndWait();
        result.ifPresent(req -> {
            try {
                SaleResponse sale = saleService.createSale(req);
                showSaleSuccessDialog(sale);
                loadSales();
            } catch (Exception ex) {
                showError("Erreur lors de la création: " + ex.getMessage());
            }
        });
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Register new client sub-dialog
    // ══════════════════════════════════════════════════════════════════════════

    private CustomerResponse showRegisterClientDialog() {
        Dialog<CustomerResponse> dialog = new Dialog<>();
        dialog.setTitle("Nouveau Client");
        dialog.setHeaderText("Enregistrer un nouveau client");

        ButtonType saveBtn = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10); grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField nameField    = new TextField(); nameField.setPromptText("Nom complet *");
        TextField phoneField   = new TextField(); phoneField.setPromptText("Téléphone (identifiant unique)");
        TextField emailField   = new TextField(); emailField.setPromptText("Email");
        TextField addressField = new TextField(); addressField.setPromptText("Adresse");
        TextField marginField  = new TextField(); marginField.setPromptText("Marge bénéficiaire % (ex: 30)");

        grid.add(new Label("Nom *:"),    0, 0); grid.add(nameField,    1, 0);
        grid.add(new Label("Téléphone:"), 0, 1); grid.add(phoneField,   1, 1);
        grid.add(new Label("Email:"),    0, 2); grid.add(emailField,   1, 2);
        grid.add(new Label("Adresse:"),  0, 3); grid.add(addressField, 1, 3);
        grid.add(new Label("Marge %:"),  0, 4); grid.add(marginField,  1, 4);

        Label hint = new Label("La marge définit le prix de vente = Prix achat × (1 + marge/100)");
        hint.setStyle("-fx-text-fill:grey; -fx-font-size:11px;");
        grid.add(hint, 0, 5, 2, 1);

        dialog.getDialogPane().setContent(grid);

        dialog.setResultConverter(btn -> {
            if (btn != saveBtn) return null;
            if (nameField.getText().isBlank()) { showError("Le nom est obligatoire."); return null; }
            CustomerRequest req = new CustomerRequest();
            req.setName(nameField.getText().trim());
            req.setPhone(phoneField.getText().trim());
            req.setEmail(emailField.getText().trim());
            req.setAddress(addressField.getText().trim());
            if (!marginField.getText().isBlank()) {
                try { req.setDefaultMarginPercent(new BigDecimal(marginField.getText().trim())); }
                catch (NumberFormatException ex) { showError("Marge invalide."); return null; }
            }
            try {
                return customerService.create(req);
            } catch (Exception ex) {
                showError("Erreur: " + ex.getMessage());
                return null;
            }
        });

        return dialog.showAndWait().orElse(null);
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Credit payment dialog
    // ══════════════════════════════════════════════════════════════════════════

    private void showCreditPaymentDialog(SaleResponse sale) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Paiement crédit");
        dialog.setHeaderText(String.format("Facture: %s\nClient: %s\nReste à payer: %.2f MAD",
                sale.getInvoiceNumber(),
                sale.getCustomerName() != null ? sale.getCustomerName() :
                        (sale.getClientName() != null ? sale.getClientName() : "—"),
                sale.getRemainingAmount()));

        ButtonType payBtn = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(payBtn, ButtonType.CANCEL);

        VBox content = new VBox(10);
        content.setPadding(new Insets(16));
        TextField amountField = new TextField();
        amountField.setPromptText("Montant à encaisser (MAD)");
        TextField notesField = new TextField();
        notesField.setPromptText("Remarque (optionnel)");
        Label remainLabel = new Label();
        remainLabel.setStyle("-fx-text-fill:#e67e22; -fx-font-weight:bold;");

        amountField.textProperty().addListener((obs, o, val) -> {
            try {
                BigDecimal paid = new BigDecimal(val);
                BigDecimal rem  = sale.getRemainingAmount().subtract(paid).max(BigDecimal.ZERO);
                remainLabel.setText(rem.compareTo(BigDecimal.ZERO) == 0
                        ? "✅ Facture entièrement réglée!"
                        : String.format("Reste après ce paiement: %.2f MAD", rem));
            } catch (NumberFormatException ignore) { remainLabel.setText(""); }
        });

        content.getChildren().addAll(
                new Label("Montant reçu (MAD):"), amountField,
                new Label("Remarque:"), notesField,
                remainLabel);
        dialog.getDialogPane().setContent(content);

        dialog.setResultConverter(btn -> {
            if (btn != payBtn) return null;
            BigDecimal amount;
            try {
                amount = new BigDecimal(amountField.getText().trim());
                if (amount.compareTo(BigDecimal.ZERO) <= 0) throw new NumberFormatException();
            } catch (NumberFormatException ex) { showError("Montant invalide."); return null; }
            try {
                customerService.addCreditPayment(sale.getId(), amount, notesField.getText().trim());
                loadSales();
            } catch (Exception ex) { showError("Erreur: " + ex.getMessage()); }
            return null;
        });

        dialog.showAndWait();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Success dialog after sale
    // ══════════════════════════════════════════════════════════════════════════

    private void showSaleSuccessDialog(SaleResponse sale) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Vente créée");
        alert.setHeaderText("✅ Facture: " + sale.getInvoiceNumber());

        boolean isCredit = sale.getPaymentMethod() == Sale.PaymentMethod.CREDIT
                && sale.getRemainingAmount() != null
                && sale.getRemainingAmount().compareTo(BigDecimal.ZERO) > 0;

        String msg = String.format("Client: %s\nTotal TTC: %.2f MAD\nPayé: %.2f MAD\n",
                sale.getCustomerName() != null ? sale.getCustomerName() :
                        (sale.getClientName() != null ? sale.getClientName() : "Anonyme"),
                sale.getTotalAmount(), sale.getAmountPaid());

        if (isCredit) {
            msg += String.format("⚠ Reste à payer: %.2f MAD", sale.getRemainingAmount());
        } else {
            msg += String.format("Monnaie rendue: %.2f MAD", sale.getChangeAmount());
        }

        alert.setContentText(msg);
        alert.showAndWait();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  PDF download
    // ══════════════════════════════════════════════════════════════════════════

    private void downloadPdf(SaleResponse sale) {
        Task<byte[]> task = new Task<>() {
            @Override protected byte[] call() { return saleService.generateInvoicePdf(sale.getId()); }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            try {
                byte[] pdf = task.getValue();
                javafx.stage.FileChooser chooser = new javafx.stage.FileChooser();
                chooser.setTitle("Enregistrer la Facture");
                chooser.setInitialFileName("Facture-" + sale.getInvoiceNumber() + ".pdf");
                chooser.getExtensionFilters().add(
                        new javafx.stage.FileChooser.ExtensionFilter("PDF", "*.pdf"));
                java.io.File file = chooser.showSaveDialog(salesTable.getScene().getWindow());
                if (file != null) {
                    java.nio.file.Files.write(file.toPath(), pdf);
                    showInfo("Facture enregistrée:\n" + file.getPath());
                }
            } catch (Exception ex) { showError("Erreur PDF: " + ex.getMessage()); }
        }));
        task.setOnFailed(e -> showError("Erreur génération PDF"));
        new Thread(task).start();
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Cancel sale
    // ══════════════════════════════════════════════════════════════════════════

    private void confirmCancel(SaleResponse sale) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Annuler la vente");
        confirm.setContentText("Annuler la facture " + sale.getInvoiceNumber()
                + " ?\nLe stock sera restauré.");
        confirm.showAndWait().filter(b -> b == ButtonType.OK).ifPresent(b -> {
            try {
                saleService.cancelSale(sale.getId());
                loadSales();
            } catch (Exception ex) { showError("Erreur: " + ex.getMessage()); }
        });
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Helpers
    // ══════════════════════════════════════════════════════════════════════════

    /**
     * Calculates the unit price for a product given a selected customer and
     * optional manual margin override.
     */
    private BigDecimal computePrice(ProductResponse product,
                                    CustomerResponse customer,
                                    String marginOverrideText) {
        // 1. Manual override in the UI field takes highest priority
        if (marginOverrideText != null && !marginOverrideText.isBlank()) {
            try {
                BigDecimal manualMargin = new BigDecimal(marginOverrideText.trim());
                return product.getPurchasePrice()
                        .multiply(BigDecimal.ONE.add(manualMargin.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP)))
                        .setScale(2, RoundingMode.HALF_UP);
            } catch (NumberFormatException ignore) { /* fall through */ }
        }
        // 2. Customer's stored margin
        if (customer != null && customer.getDefaultMarginPercent() != null) {
            return product.getPurchasePrice()
                    .multiply(BigDecimal.ONE.add(
                            customer.getDefaultMarginPercent().divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP)))
                    .setScale(2, RoundingMode.HALF_UP);
        }
        // 3. Product default selling price
        return product.getSellingPrice();
    }

    private void updateCartTotal(Label label) {
        BigDecimal total = cartItems.stream()
                .map(ci -> ci.lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        label.setText(String.format("Sous-total HT: %.2f MAD  →  TTC (20%%): %.2f MAD",
                total, total.multiply(new BigDecimal("1.20")).setScale(2, RoundingMode.HALF_UP)));
    }

    private static Button styledButton(String text, String color) {
        Button btn = new Button(text);
        btn.setStyle("-fx-background-color:" + color
                + "; -fx-text-fill:white; -fx-cursor:hand; -fx-font-size:11px;"
                + " -fx-background-radius:4;");
        return btn;
    }

    private static void showError(String msg) {
        new Alert(Alert.AlertType.ERROR, msg, ButtonType.OK).showAndWait();
    }

    private static void showInfo(String msg) {
        new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK).showAndWait();
    }
}
