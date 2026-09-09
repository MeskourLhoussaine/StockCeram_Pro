package com.stockceram.ui.controller;

import com.stockceram.entity.StockMovement;
import com.stockceram.repository.StockMovementRepository;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class StockMovementsController {

    private final StockMovementRepository stockMovementRepository;

    @FXML private TableView<StockMovement> movementsTable;
    @FXML private TableColumn<StockMovement, String> colDate;
    @FXML private TableColumn<StockMovement, String> colType;
    @FXML private TableColumn<StockMovement, String> colProduct;
    @FXML private TableColumn<StockMovement, String> colRef;
    @FXML private TableColumn<StockMovement, String> colQty;
    @FXML private TableColumn<StockMovement, String> colBefore;
    @FXML private TableColumn<StockMovement, String> colAfter;
    @FXML private TableColumn<StockMovement, String> colReference;
    @FXML private TableColumn<StockMovement, String> colReason;
    @FXML private TableColumn<StockMovement, String> colUser;
    @FXML private DatePicker fromDate;
    @FXML private DatePicker toDate;
    @FXML private ComboBox<String> typeFilter;
    @FXML private TextField searchField;
    @FXML private Label totalLabel;

    private static final DateTimeFormatter DT_FMT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private List<StockMovement> allMovements = List.of();

    @FXML
    public void initialize() {
        setupTable();
        setupFilters();
        setupAutoFiltering();
        loadMovements();
    }

    private void setupTable() {

        // Date column (secure against null)
        colDate.setCellValueFactory(d -> {
            LocalDateTime date = d.getValue().getMovementDate();
            return new SimpleStringProperty(
                    date != null ? date.format(DT_FMT) : "—"
            );
        });

        // Movement type (colored)
        colType.setCellValueFactory(d ->
                new SimpleStringProperty(d.getValue().getMovementType().getLabel())
        );

        colType.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);

                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                    return;
                }

                setText(item);

                StockMovement.MovementType type =
                        getTableRow().getItem().getMovementType();

                switch (type) {
                    case SALE -> setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
                    case PURCHASE -> setStyle("-fx-text-fill: #27ae60; -fx-font-weight: bold;");
                    case ADJUSTMENT_POSITIVE -> setStyle("-fx-text-fill: #2980b9;");
                    case ADJUSTMENT_NEGATIVE -> setStyle("-fx-text-fill: #e67e22;");
                    case RETURN -> setStyle("-fx-text-fill: #8e44ad;");
                    case LOSS -> setStyle("-fx-text-fill: #c0392b;");
                    default -> setStyle("");
                }
            }
        });

        colProduct.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getProduct() != null ?
                                d.getValue().getProduct().getName() : "—"
                )
        );

        colRef.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getProduct() != null ?
                                d.getValue().getProduct().getReference() : "—"
                )
        );

        colQty.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getQuantity() != null ?
                                d.getValue().getQuantity().toPlainString() : "0"
                )
        );

        colBefore.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getQuantityBefore() != null ?
                                d.getValue().getQuantityBefore().toPlainString() : "0"
                )
        );

        colAfter.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getQuantityAfter() != null ?
                                d.getValue().getQuantityAfter().toPlainString() : "0"
                )
        );

        // Color after column (green/red)
        colAfter.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);

                if (empty || item == null || getTableRow().getItem() == null) {
                    setText(null);
                    setStyle("");
                    return;
                }

                setText(item);

                StockMovement m = getTableRow().getItem();

                if (m.getQuantityAfter() != null &&
                        m.getQuantityBefore() != null &&
                        m.getQuantityAfter().compareTo(m.getQuantityBefore()) < 0) {

                    setStyle("-fx-text-fill: #e74c3c;");
                } else {
                    setStyle("-fx-text-fill: #27ae60;");
                }
            }
        });

        colReference.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getReference() != null ?
                                d.getValue().getReference() : "—"
                )
        );

        colReason.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getReason() != null ?
                                d.getValue().getReason() : "—"
                )
        );

        colUser.setCellValueFactory(d ->
                new SimpleStringProperty(
                        d.getValue().getPerformedBy() != null ?
                                d.getValue().getPerformedBy().getFullName() : "—"
                )
        );
    }

    private void setupFilters() {

        typeFilter.getItems().add("Tous les types");
        for (StockMovement.MovementType t : StockMovement.MovementType.values()) {
            typeFilter.getItems().add(t.getLabel());
        }
        typeFilter.setValue("Tous les types");

        fromDate.setValue(LocalDate.now().withDayOfMonth(1));
        toDate.setValue(LocalDate.now());
    }

    private void setupAutoFiltering() {
        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilters());
        typeFilter.valueProperty().addListener((obs, oldVal, newVal) -> applyFilters());
    }

    @FXML
    public void refresh() {
        loadMovements();
    }

    /** Appelé par le bouton "Filtrer" dans le FXML (onAction="#filterByDate") */
    @FXML
    public void filterByDate() {
        loadMovements();
    }

    /** Appelé par le TextField de recherche (onKeyReleased="#onSearch") */
    @FXML
    public void onSearch() {
        applyFilters();
    }

    /** Appelé par le ComboBox type (onAction="#onTypeFilter") */
    @FXML
    public void onTypeFilter() {
        applyFilters();
    }

    private void loadMovements() {

        Task<List<StockMovement>> task = new Task<>() {
            @Override
            protected List<StockMovement> call() {

                LocalDateTime from = fromDate.getValue() != null
                        ? fromDate.getValue().atStartOfDay()
                        : LocalDate.now().minusMonths(1).atStartOfDay();

                LocalDateTime to = toDate.getValue() != null
                        ? toDate.getValue().plusDays(1).atStartOfDay()
                        : LocalDate.now().plusDays(1).atStartOfDay();

                return stockMovementRepository.findMovementsInRange(from, to);
            }
        };

        task.setOnSucceeded(e -> {
            allMovements = task.getValue();
            applyFilters();
        });

        task.setOnFailed(e ->
                log.error("Error loading stock movements", task.getException())
        );

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void applyFilters() {

        String search = searchField.getText() != null ?
                searchField.getText().trim().toLowerCase() : "";

        String selectedType = typeFilter.getValue();

        List<StockMovement> filtered = allMovements.stream()
                .filter(m -> {

                    boolean matchesType =
                            selectedType == null
                                    || selectedType.equals("Tous les types")
                                    || m.getMovementType().getLabel().equals(selectedType);

                    if (!matchesType) return false;

                    if (search.isEmpty()) return true;

                    String productName =
                            m.getProduct() != null ?
                                    m.getProduct().getName().toLowerCase() : "";

                    String productRef =
                            m.getProduct() != null ?
                                    m.getProduct().getReference().toLowerCase() : "";

                    String ref =
                            m.getReference() != null ?
                                    m.getReference().toLowerCase() : "";

                    return productName.contains(search)
                            || productRef.contains(search)
                            || ref.contains(search);
                })
                .collect(Collectors.toList());

        movementsTable.setItems(FXCollections.observableArrayList(filtered));

        totalLabel.setText(filtered.size() + " mouvement(s)");
    }
}