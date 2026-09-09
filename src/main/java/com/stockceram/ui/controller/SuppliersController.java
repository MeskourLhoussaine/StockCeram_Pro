package com.stockceram.ui.controller;

import com.stockceram.dto.request.SupplierRequest;
import com.stockceram.dto.response.SupplierResponse;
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

import java.util.Optional;

@Component
@Slf4j
public class SuppliersController {

    @Autowired
    private SupplierService supplierService;

    @FXML private TableView<SupplierResponse> suppliersTable;
    @FXML private TableColumn<SupplierResponse, String> colCode;
    @FXML private TableColumn<SupplierResponse, String> colName;
    @FXML private TableColumn<SupplierResponse, String> colPhone;
    @FXML private TableColumn<SupplierResponse, String> colEmail;
    @FXML private TableColumn<SupplierResponse, String> colContact;
    @FXML private TableColumn<SupplierResponse, String> colProducts;
    @FXML private TableColumn<SupplierResponse, String> colStatus;
    @FXML private TableColumn<SupplierResponse, Void> colActions;
    @FXML private TextField searchField;
    @FXML private Label totalLabel;
    @FXML private Button btnAdd;

    @FXML
    public void initialize() {
        setupTable();
        if (!SessionManager.isAdmin()) {
            btnAdd.setVisible(false);
        }
        loadSuppliers();
    }

    private void setupTable() {
        colCode.setCellValueFactory(new PropertyValueFactory<>("code"));
        colName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colPhone.setCellValueFactory(new PropertyValueFactory<>("phone"));
        colEmail.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getEmail() != null ? d.getValue().getEmail() : "—"
        ));
        colContact.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getContactPerson() != null ? d.getValue().getContactPerson() : "—"
        ));
        colProducts.setCellValueFactory(d -> new SimpleStringProperty(
                String.valueOf(d.getValue().getProductCount())
        ));
        colStatus.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().isActive() ? "✓ Actif" : "✗ Inactif"
        ));

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button editBtn   = new Button("✏");
            private final Button deleteBtn = new Button("🗑");
            private final HBox box = new HBox(4, editBtn, deleteBtn);
            {
                editBtn.setStyle("-fx-background-color: #3498db; -fx-text-fill:white; -fx-cursor:hand;");
                deleteBtn.setStyle("-fx-background-color: #e74c3c; -fx-text-fill:white; -fx-cursor:hand;");
                deleteBtn.setVisible(SessionManager.isAdmin());
                editBtn.setOnAction(e -> showDialog(getTableView().getItems().get(getIndex())));
                deleteBtn.setOnAction(e -> confirmDelete(getTableView().getItems().get(getIndex())));
            }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    @FXML
    public void onSearch() {
        loadSuppliers();
    }

    @FXML
    public void showAddDialog() {
        showDialog(null);
    }

    private void loadSuppliers() {
        Task<Page<SupplierResponse>> task = new Task<>() {
            @Override protected Page<SupplierResponse> call() {
                String q = searchField != null ? searchField.getText().trim() : "";
                PageRequest pr = PageRequest.of(0, 100, Sort.by("name").ascending());
                if (!q.isEmpty()) return supplierService.search(q, pr);
                return supplierService.findAll(pr);
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            Page<SupplierResponse> page = task.getValue();
            suppliersTable.setItems(FXCollections.observableArrayList(page.getContent()));
            totalLabel.setText(page.getTotalElements() + " fournisseur(s)");
        }));
        new Thread(task).start();
    }

    private void showDialog(SupplierResponse existing) {
        Dialog<SupplierRequest> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Nouveau Fournisseur" : "Modifier Fournisseur");

        ButtonType saveBtn = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(12); grid.setVgap(12);
        grid.setPadding(new Insets(20));

        TextField codeField    = new TextField(existing != null ? existing.getCode() : "");
        TextField nameField    = new TextField(existing != null ? existing.getName() : "");
        TextField phoneField   = new TextField(existing != null ? existing.getPhone() : "");
        TextField faxField     = new TextField(existing != null ? existing.getFax() : "");
        TextField emailField   = new TextField(existing != null ? existing.getEmail() : "");
        TextField contactField = new TextField(existing != null ? existing.getContactPerson() : "");
        TextField iceField     = new TextField(existing != null ? existing.getIce() : "");
        TextField rcField      = new TextField(existing != null ? existing.getRc() : "");
        TextArea notesArea     = new TextArea(existing != null ? existing.getNotes() : "");
        notesArea.setPrefRowCount(3);

        grid.addRow(0, new Label("Code *"),   codeField,    new Label("Nom *"),     nameField);
        grid.addRow(1, new Label("Téléphone"), phoneField,   new Label("Fax"),       faxField);
        grid.addRow(2, new Label("Email"),     emailField,   new Label("Contact"),   contactField);
        grid.addRow(3, new Label("ICE"),       iceField,     new Label("RC"),        rcField);
        grid.addRow(4, new Label("Notes"),     notesArea);

        GridPane.setHgrow(codeField, Priority.ALWAYS);
        GridPane.setHgrow(nameField, Priority.ALWAYS);

        dialog.getDialogPane().setContent(grid);

        dialog.setResultConverter(btn -> {
            if (btn == saveBtn) {
                SupplierRequest req = new SupplierRequest();
                req.setCode(codeField.getText().trim());
                req.setName(nameField.getText().trim());
                req.setPhone(phoneField.getText().trim());
                req.setFax(faxField.getText().trim());
                req.setEmail(emailField.getText().trim());
                req.setContactPerson(contactField.getText().trim());
                req.setIce(iceField.getText().trim());
                req.setRc(rcField.getText().trim());
                req.setNotes(notesArea.getText().trim());
                req.setActive(true);
                return req;
            }
            return null;
        });

        Optional<SupplierRequest> result = dialog.showAndWait();
        result.ifPresent(req -> {
            try {
                if (existing == null) supplierService.create(req);
                else supplierService.update(existing.getId(), req);
                loadSuppliers();
            } catch (Exception ex) {
                new Alert(Alert.AlertType.ERROR, "Erreur: " + ex.getMessage()).showAndWait();
            }
        });
    }

    private void confirmDelete(SupplierResponse supplier) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setContentText("Supprimer le fournisseur: " + supplier.getName() + " ?");
        confirm.showAndWait().filter(b -> b == ButtonType.OK).ifPresent(b -> {
            try {
                supplierService.delete(supplier.getId());
                loadSuppliers();
            } catch (Exception ex) {
                new Alert(Alert.AlertType.ERROR, "Erreur: " + ex.getMessage()).showAndWait();
            }
        });
    }
}
