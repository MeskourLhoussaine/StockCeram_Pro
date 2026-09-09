package com.stockceram.ui.controller;

import com.stockceram.dto.request.CustomerRequest;
import com.stockceram.dto.response.CustomerResponse;
import com.stockceram.service.CustomerService;
import com.stockceram.ui.util.SessionManager;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@Slf4j
public class CustomersController {

    @Autowired
    private CustomerService customerService;

    // ── Table ──────────────────────────────────────────────────────────────────
    @FXML private TableView<CustomerResponse> customersTable;
    @FXML private TableColumn<CustomerResponse, String> colName;
    @FXML private TableColumn<CustomerResponse, String> colPhone;
    @FXML private TableColumn<CustomerResponse, String> colEmail;
    @FXML private TableColumn<CustomerResponse, String> colAddress;
    @FXML private TableColumn<CustomerResponse, String> colMargin;
    @FXML private TableColumn<CustomerResponse, String> colDebt;
    @FXML private TableColumn<CustomerResponse, String> colStatus;
    @FXML private TableColumn<CustomerResponse, Void>   colActions;

    // ── Filtres ────────────────────────────────────────────────────────────────
    @FXML private TextField        searchField;
    @FXML private ComboBox<String> debtFilter;
    @FXML private Label            totalLabel;
    @FXML private Pagination       pagination;
    @FXML private Button           btnAddCustomer;

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int PAGE_SIZE = 25;
    private int currentPage = 0;

    // Cache pour le filtrage client-side
    private List<CustomerResponse> allCustomers = List.of();

    // ══════════════════════════════════════════════════════════════════════════
    //  Init
    // ══════════════════════════════════════════════════════════════════════════

    @FXML
    public void initialize() {
        setupTable();
        setupFilters();

        // Seul l'admin peut ajouter/supprimer
        if (!SessionManager.isAdmin()) {
            if (btnAddCustomer != null) {
                btnAddCustomer.setVisible(false);
                btnAddCustomer.setManaged(false);
            }
        }

        if (pagination != null) {
            pagination.currentPageIndexProperty().addListener((obs, o, n) -> {
                currentPage = n.intValue();
                applyFilters();
            });
        }

        loadCustomers();
    }

    @FXML public void refresh()      { loadCustomers(); }
    @FXML public void onSearch()     { currentPage = 0; applyFilters(); }
    @FXML public void onDebtFilter() { currentPage = 0; applyFilters(); }

    // ══════════════════════════════════════════════════════════════════════════
    //  Table setup
    // ══════════════════════════════════════════════════════════════════════════

    private void setupTable() {
        colName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getName()));

        colPhone.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getPhone() != null ? d.getValue().getPhone() : "—"));

        colEmail.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getEmail() != null ? d.getValue().getEmail() : "—"));

        colAddress.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getAddress() != null ? d.getValue().getAddress() : "—"));

        colMargin.setCellValueFactory(d -> {
            BigDecimal m = d.getValue().getDefaultMarginPercent();
            return new SimpleStringProperty(m != null ? m.toPlainString() + "%" : "—");
        });

        // Colonne dette — rouge si > 0
        colDebt.setCellValueFactory(d -> {
            BigDecimal debt = d.getValue().getTotalDebt();
            if (debt == null || debt.compareTo(BigDecimal.ZERO) == 0)
                return new SimpleStringProperty("0.00");
            return new SimpleStringProperty(String.format("%.2f", debt));
        });
        colDebt.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                if (!"0.00".equals(item)) {
                    setStyle("-fx-text-fill:#e74c3c; -fx-font-weight:bold;");
                } else {
                    setStyle("-fx-text-fill:#27ae60;");
                }
            }
        });

        // Colonne statut
        colStatus.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().isActive() ? "✓ Actif" : "✗ Inactif"));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                setStyle(item.startsWith("✓")
                        ? "-fx-text-fill:#27ae60; -fx-font-weight:bold;"
                        : "-fx-text-fill:#e74c3c;");
            }
        });

        // Colonne actions
        colActions.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Void v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                    setGraphic(null); return;
                }
                CustomerResponse c = getTableRow().getItem();
                setGraphic(buildActionBox(c));
            }
        });

        // Surligner les lignes avec dette
        customersTable.setRowFactory(tv -> new TableRow<>() {
            @Override protected void updateItem(CustomerResponse c, boolean empty) {
                super.updateItem(c, empty);
                if (empty || c == null) { setStyle(""); return; }
                if (c.getTotalDebt() != null && c.getTotalDebt().compareTo(BigDecimal.ZERO) > 0) {
                    setStyle("-fx-background-color: #fff8f0;"); // fond orange pâle
                } else {
                    setStyle("");
                }
            }
        });
    }

    private HBox buildActionBox(CustomerResponse c) {
        Button editBtn = styledButton("✏ Modifier", "#3498db");
        editBtn.setOnAction(e -> showEditCustomerDialog(c));

        HBox box = new HBox(6, editBtn);

        // Bouton historique des ventes
        Button histBtn = styledButton("📋 Ventes", "#8e44ad");
        histBtn.setOnAction(e -> showCustomerSalesHistory(c));
        box.getChildren().add(histBtn);

        // Bouton désactivation (admin uniquement)
        if (SessionManager.isAdmin()) {
            Button toggleBtn = c.isActive()
                    ? styledButton("🚫 Désactiver", "#e74c3c")
                    : styledButton("✅ Activer",    "#27ae60");
            toggleBtn.setOnAction(e -> toggleCustomerStatus(c));
            box.getChildren().add(toggleBtn);
        }

        return box;
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Filtres
    // ══════════════════════════════════════════════════════════════════════════

    private void setupFilters() {
        debtFilter.getItems().addAll("Tous les clients", "Avec dette", "Sans dette");
        debtFilter.setValue("Tous les clients");
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Chargement des données
    // ══════════════════════════════════════════════════════════════════════════

    private void loadCustomers() {
        Task<List<CustomerResponse>> task = new Task<>() {
            @Override protected List<CustomerResponse> call() {
                return customerService.findAll();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            allCustomers = task.getValue();
            applyFilters();
        }));
        task.setOnFailed(e -> {
            log.error("Erreur chargement clients", task.getException());
            Platform.runLater(() -> showAlert(Alert.AlertType.ERROR, "Erreur",
                    "Impossible de charger les clients : " + task.getException().getMessage()));
        });
        Thread t = new Thread(task);
        t.setDaemon(true);
        t.start();
    }

    private void applyFilters() {
        String search    = searchField.getText() != null ? searchField.getText().trim().toLowerCase() : "";
        String debtVal   = debtFilter.getValue();

        List<CustomerResponse> filtered = allCustomers.stream()
                .filter(c -> {
                    // Filtre texte
                    if (!search.isEmpty()) {
                        boolean matchName  = c.getName().toLowerCase().contains(search);
                        boolean matchPhone = c.getPhone() != null && c.getPhone().contains(search);
                        boolean matchEmail = c.getEmail() != null && c.getEmail().toLowerCase().contains(search);
                        if (!matchName && !matchPhone && !matchEmail) return false;
                    }
                    // Filtre dette
                    if ("Avec dette".equals(debtVal)) {
                        return c.getTotalDebt() != null && c.getTotalDebt().compareTo(BigDecimal.ZERO) > 0;
                    }
                    if ("Sans dette".equals(debtVal)) {
                        return c.getTotalDebt() == null || c.getTotalDebt().compareTo(BigDecimal.ZERO) == 0;
                    }
                    return true;
                })
                .collect(Collectors.toList());

        // Pagination client-side
        int totalPages = Math.max(1, (int) Math.ceil((double) filtered.size() / PAGE_SIZE));
        if (pagination != null) {
            pagination.setPageCount(totalPages);
            if (currentPage >= totalPages) currentPage = 0;
        }

        int from = currentPage * PAGE_SIZE;
        int to   = Math.min(from + PAGE_SIZE, filtered.size());
        List<CustomerResponse> page = filtered.subList(from, to);

        customersTable.setItems(FXCollections.observableArrayList(page));
        if (totalLabel != null) {
            totalLabel.setText(filtered.size() + " client(s)");
        }
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Dialog — Ajouter / Modifier client
    // ══════════════════════════════════════════════════════════════════════════

    @FXML
    public void showAddCustomerDialog() {
        showCustomerDialog(null);
    }

    private void showEditCustomerDialog(CustomerResponse existing) {
        showCustomerDialog(existing);
    }

    private void showCustomerDialog(CustomerResponse existing) {
        boolean isNew = (existing == null);

        Dialog<CustomerRequest> dialog = new Dialog<>();
        dialog.setTitle(isNew ? "Nouveau Client" : "Modifier Client");
        dialog.setHeaderText(isNew ? "Enregistrer un nouveau client" : "Modifier : " + existing.getName());
        dialog.getDialogPane().setPrefWidth(520);

        ButtonType saveBtn = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12); grid.setVgap(12);
        grid.setPadding(new Insets(20));

        TextField nameField    = new TextField(existing != null ? existing.getName() : "");
        nameField.setPromptText("Nom complet *");

        TextField phoneField   = new TextField(existing != null && existing.getPhone() != null ? existing.getPhone() : "");
        phoneField.setPromptText("ex: 0612345678");

        TextField emailField   = new TextField(existing != null && existing.getEmail() != null ? existing.getEmail() : "");
        emailField.setPromptText("client@email.com");

        TextField addressField = new TextField(existing != null && existing.getAddress() != null ? existing.getAddress() : "");
        addressField.setPromptText("Adresse complète");

        TextField marginField  = new TextField(
                existing != null && existing.getDefaultMarginPercent() != null
                        ? existing.getDefaultMarginPercent().toPlainString() : "");
        marginField.setPromptText("ex: 30  →  prix = achat × 1.30");

        // Layout
        grid.add(new Label("Nom *"),        0, 0); grid.add(nameField,    1, 0);
        grid.add(new Label("Téléphone"),    0, 1); grid.add(phoneField,   1, 1);
        grid.add(new Label("Email"),        0, 2); grid.add(emailField,   1, 2);
        grid.add(new Label("Adresse"),      0, 3); grid.add(addressField, 1, 3);
        grid.add(new Label("Marge % *"),    0, 4); grid.add(marginField,  1, 4);

        Label hint = new Label("La marge définit le prix de vente automatique :\nprix = prix_achat × (1 + marge/100)");
        hint.setStyle("-fx-text-fill:#7f8c8d; -fx-font-size:11px;");
        grid.add(hint, 0, 5, 2, 1);

        // Rendre les colonnes extensibles
        ColumnConstraints cc0 = new ColumnConstraints(110);
        ColumnConstraints cc1 = new ColumnConstraints();
        cc1.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(cc0, cc1);

        dialog.getDialogPane().setContent(grid);
        Platform.runLater(nameField::requestFocus);

        dialog.setResultConverter(btn -> {
            if (btn != saveBtn) return null;
            if (nameField.getText().trim().isEmpty()) {
                showAlert(Alert.AlertType.WARNING, "Champ obligatoire", "Le nom est obligatoire.");
                return null;
            }
            CustomerRequest req = new CustomerRequest();
            req.setName(nameField.getText().trim());
            req.setPhone(phoneField.getText().trim().isEmpty() ? null : phoneField.getText().trim());
            req.setEmail(emailField.getText().trim().isEmpty()   ? null : emailField.getText().trim());
            req.setAddress(addressField.getText().trim().isEmpty() ? null : addressField.getText().trim());
            if (!marginField.getText().trim().isEmpty()) {
                try {
                    req.setDefaultMarginPercent(new BigDecimal(marginField.getText().trim()));
                } catch (NumberFormatException ex) {
                    showAlert(Alert.AlertType.ERROR, "Erreur", "Marge invalide (nombre attendu).");
                    return null;
                }
            }
            return req;
        });

        Optional<CustomerRequest> result = dialog.showAndWait();
        result.ifPresent(req -> {
            try {
                if (isNew) {
                    customerService.create(req);
                    showAlert(Alert.AlertType.INFORMATION, "Succès", "Client créé avec succès ✓");
                } else {
                    customerService.update(existing.getId(), req);
                    showAlert(Alert.AlertType.INFORMATION, "Succès", "Client mis à jour ✓");
                }
                loadCustomers();
            } catch (Exception ex) {
                log.error("Erreur sauvegarde client", ex);
                showAlert(Alert.AlertType.ERROR, "Erreur", ex.getMessage());
            }
        });
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Dialog — Historique des ventes du client
    // ══════════════════════════════════════════════════════════════════════════

    private void showCustomerSalesHistory(CustomerResponse customer) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.setTitle("Historique ventes — " + customer.getName());
        dialog.setHeaderText(
                "Client : " + customer.getName()
                + (customer.getPhone() != null ? "  ·  " + customer.getPhone() : "")
                + "\nDette totale : "
                + (customer.getTotalDebt() != null
                        ? String.format("%.2f MAD", customer.getTotalDebt()) : "0.00 MAD"));
        dialog.getDialogPane().setPrefWidth(700);
        dialog.getDialogPane().setPrefHeight(420);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        // Résumé dette
        VBox content = new VBox(12);
        content.setPadding(new Insets(16));

        // KPI ligne
        HBox kpiRow = new HBox(24);
        kpiRow.setStyle("-fx-background-color:#f8f9fa; -fx-background-radius:8; -fx-padding:12;");

        VBox kpiDebt = kpiBox("💳 Dette restante",
                customer.getTotalDebt() != null && customer.getTotalDebt().compareTo(BigDecimal.ZERO) > 0
                        ? String.format("%.2f MAD", customer.getTotalDebt())
                        : "Soldé ✓",
                customer.getTotalDebt() != null && customer.getTotalDebt().compareTo(BigDecimal.ZERO) > 0
                        ? "#e74c3c" : "#27ae60");

        VBox kpiMargin = kpiBox("📊 Marge appliquée",
                customer.getDefaultMarginPercent() != null
                        ? customer.getDefaultMarginPercent().toPlainString() + "%" : "Aucune",
                "#1a73e8");

        kpiRow.getChildren().addAll(kpiDebt, kpiMargin);
        content.getChildren().add(kpiRow);

        // Message info
        Label infoLabel = new Label(
                "Pour consulter le détail des factures, utilisez la section Ventes\net filtrez par nom du client.");
        infoLabel.setStyle("-fx-text-fill:#555; -fx-font-size:12px;");
        content.getChildren().add(infoLabel);

        dialog.getDialogPane().setContent(content);
        dialog.showAndWait();
    }

    private VBox kpiBox(String title, String value, String color) {
        Label t = new Label(title);
        t.setStyle("-fx-font-size:11px; -fx-text-fill:#666;");
        Label v = new Label(value);
        v.setStyle("-fx-font-size:16px; -fx-font-weight:bold; -fx-text-fill:" + color + ";");
        return new VBox(2, t, v);
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Activer / Désactiver client
    // ══════════════════════════════════════════════════════════════════════════

    private void toggleCustomerStatus(CustomerResponse c) {
        String action = c.isActive() ? "désactiver" : "réactiver";
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirmer");
        confirm.setContentText("Voulez-vous " + action + " le client " + c.getName() + " ?");
        confirm.showAndWait().filter(b -> b == ButtonType.OK).ifPresent(b -> {
            try {
                CustomerRequest req = new CustomerRequest();
                req.setName(c.getName());
                req.setPhone(c.getPhone());
                req.setEmail(c.getEmail());
                req.setAddress(c.getAddress());
                req.setDefaultMarginPercent(c.getDefaultMarginPercent());
                req.setActive(!c.isActive());
                customerService.update(c.getId(), req);
                loadCustomers();
            } catch (Exception ex) {
                showAlert(Alert.AlertType.ERROR, "Erreur", ex.getMessage());
            }
        });
    }

    // ══════════════════════════════════════════════════════════════════════════
    //  Helpers
    // ══════════════════════════════════════════════════════════════════════════

    private static Button styledButton(String text, String color) {
        Button btn = new Button(text);
        btn.setStyle("-fx-background-color:" + color
                + "; -fx-text-fill:white; -fx-cursor:hand; -fx-font-size:11px;"
                + " -fx-background-radius:4;");
        return btn;
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Platform.runLater(() -> {
            Alert a = new Alert(type);
            a.setTitle(title);
            a.setHeaderText(null);
            a.setContentText(msg);
            a.showAndWait();
        });
    }
}
