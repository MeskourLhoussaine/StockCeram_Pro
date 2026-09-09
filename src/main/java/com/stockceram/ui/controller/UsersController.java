package com.stockceram.ui.controller;

import com.stockceram.dto.request.UserRequest;
import com.stockceram.entity.User;
import com.stockceram.repository.UserRepository;
import com.stockceram.ui.util.SessionManager;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
@Slf4j
public class UsersController {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @FXML private TableView<User> usersTable;
    @FXML private TableColumn<User, String> colUsername;
    @FXML private TableColumn<User, String> colFullName;
    @FXML private TableColumn<User, String> colRole;
    @FXML private TableColumn<User, String> colEmail;
    @FXML private TableColumn<User, String> colPhone;
    @FXML private TableColumn<User, String> colStatus;
    @FXML private TableColumn<User, String> colCreated;
    @FXML private TableColumn<User, Void>   colActions;
    @FXML private TextField  searchField;
    @FXML private ComboBox<String> roleFilter;
    @FXML private Label totalLabel;

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private List<User> allUsers = List.of();

    @FXML
    public void initialize() {
        if (!SessionManager.isAdmin()) {
            // Non-admin: hide table and show message
            usersTable.setPlaceholder(new Label("⛔ Accès réservé aux administrateurs"));
            return;
        }
        setupTable();
        setupFilters();
        loadUsers();
    }

    private void setupTable() {
        colUsername.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUsername()));
        colFullName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getFullName()));
        colRole.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) { setText(null); return; }
                User.Role role = getTableRow().getItem().getRole();
                setText(role == User.Role.ADMIN ? "🔑 Admin" : "👤 Caissier");
                setStyle(role == User.Role.ADMIN
                        ? "-fx-text-fill: #8e44ad; -fx-font-weight:bold;"
                        : "-fx-text-fill: #2980b9;");
            }
        });
        colEmail.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getEmail() != null ? d.getValue().getEmail() : "—"
        ));
        colPhone.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getPhone() != null ? d.getValue().getPhone() : "—"
        ));
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getTableRow() == null || getTableRow().getItem() == null) { setText(null); return; }
                boolean enabled = getTableRow().getItem().isEnabled();
                setText(enabled ? "✓ Actif" : "✗ Inactif");
                setStyle(enabled ? "-fx-text-fill: #27ae60;" : "-fx-text-fill: #e74c3c;");
            }
        });
        colCreated.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getCreatedAt() != null ? d.getValue().getCreatedAt().format(DT_FMT) : "—"
        ));

        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button editBtn     = new Button("✏ Modifier");
            private final Button toggleBtn   = new Button("⏸");
            private final Button resetPwdBtn = new Button("🔑");
            private final HBox box = new HBox(4, editBtn, toggleBtn, resetPwdBtn);
            {
                editBtn.setStyle("-fx-background-color: #3498db; -fx-text-fill:white; -fx-cursor:hand; -fx-font-size:11px;");
                toggleBtn.setStyle("-fx-background-color: #f39c12; -fx-text-fill:white; -fx-cursor:hand;");
                resetPwdBtn.setStyle("-fx-background-color: #9b59b6; -fx-text-fill:white; -fx-cursor:hand;");

                // Prevent self-deactivation
                editBtn.setOnAction(e -> showEditDialog(getTableView().getItems().get(getIndex())));
                toggleBtn.setOnAction(e -> toggleUserStatus(getTableView().getItems().get(getIndex())));
                resetPwdBtn.setOnAction(e -> resetPassword(getTableView().getItems().get(getIndex())));
            }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) { setGraphic(null); return; }
                User u = getTableView().getItems().get(getIndex());
                // Can't toggle yourself
                Long currentId = SessionManager.getCurrentUserId();
                toggleBtn.setDisable(currentId != null && currentId.equals(u.getId()));
                toggleBtn.setText(u.isEnabled() ? "⏸ Désactiver" : "▶ Activer");
                setGraphic(box);
            }
        });
    }

    private void setupFilters() {
        roleFilter.setItems(FXCollections.observableArrayList(
                "Tous", "Admin", "Caissier"
        ));
        roleFilter.setValue("Tous");
    }

    @FXML
    public void onSearch() { applyFilters(); }

    @FXML
    public void onRoleFilter() { applyFilters(); }

    @FXML
    public void showAddDialog() {
        showUserDialog(null);
    }

    private void loadUsers() {
        Task<List<User>> task = new Task<>() {
            @Override protected List<User> call() {
                return userRepository.findAll();
            }
        };
        task.setOnSucceeded(e -> Platform.runLater(() -> {
            allUsers = task.getValue();
            applyFilters();
        }));
        Thread t = new Thread(task);
        t.setDaemon(true);
        t.start();
    }

    private void applyFilters() {
        String search = searchField != null ? searchField.getText().trim().toLowerCase() : "";
        String role   = roleFilter  != null ? roleFilter.getValue() : "Tous";

        List<User> filtered = allUsers.stream()
                .filter(u -> {
                    if ("Admin".equals(role)    && u.getRole() != User.Role.ADMIN)   return false;
                    if ("Caissier".equals(role) && u.getRole() != User.Role.CASHIER) return false;
                    if (!search.isEmpty()) {
                        return u.getUsername().toLowerCase().contains(search)
                                || u.getFullName().toLowerCase().contains(search)
                                || (u.getEmail() != null && u.getEmail().toLowerCase().contains(search));
                    }
                    return true;
                })
                .collect(Collectors.toList());

        usersTable.setItems(FXCollections.observableArrayList(filtered));
        totalLabel.setText(filtered.size() + " utilisateur(s)");
    }

    private void showEditDialog(User existing) {
        showUserDialog(existing);
    }

    private void showUserDialog(User existing) {
        Dialog<UserRequest> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Nouvel Utilisateur" : "Modifier Utilisateur");

        ButtonType saveBtn = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(saveBtn, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(14); grid.setVgap(12);
        grid.setPadding(new Insets(20));

        TextField usernameField  = new TextField(existing != null ? existing.getUsername() : "");
        TextField fullNameField  = new TextField(existing != null ? existing.getFullName() : "");
        TextField emailField     = new TextField(existing != null ? existing.getEmail() : "");
        TextField phoneField     = new TextField(existing != null ? existing.getPhone() : "");
        PasswordField pwdField   = new PasswordField();
        PasswordField confirmPwd = new PasswordField();
        ComboBox<User.Role> roleCombo = new ComboBox<>(
                FXCollections.observableArrayList(User.Role.values())
        );
        roleCombo.setValue(existing != null ? existing.getRole() : User.Role.CASHIER);
        roleCombo.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(User.Role r) { return r == User.Role.ADMIN ? "Administrateur" : "Caissier"; }
            @Override public User.Role fromString(String s) { return null; }
        });

        if (existing == null) {
            pwdField.setPromptText("Mot de passe *");
            confirmPwd.setPromptText("Confirmer mot de passe *");
        } else {
            pwdField.setPromptText("Laisser vide = pas de changement");
            confirmPwd.setPromptText("Confirmer si changement");
        }

        grid.addRow(0, new Label("Nom d'utilisateur *"), usernameField,  new Label("Nom Complet *"), fullNameField);
        grid.addRow(1, new Label("Email"),               emailField,     new Label("Téléphone"),     phoneField);
        grid.addRow(2, new Label("Rôle *"),              roleCombo);
        grid.addRow(3, new Label("Mot de passe"),        pwdField,       new Label("Confirmer"),     confirmPwd);

        GridPane.setHgrow(usernameField, Priority.ALWAYS);
        GridPane.setHgrow(fullNameField, Priority.ALWAYS);

        Label errorLabel = new Label("");
        errorLabel.setStyle("-fx-text-fill: #e74c3c;");
        VBox content = new VBox(12, grid, errorLabel);
        content.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(content);

        // Validation
        javafx.scene.Node saveButton = dialog.getDialogPane().lookupButton(saveBtn);
        saveButton.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            if (usernameField.getText().trim().isEmpty() || fullNameField.getText().trim().isEmpty()) {
                errorLabel.setText("❌ Nom d'utilisateur et nom complet sont obligatoires.");
                event.consume(); return;
            }
            String pwd = pwdField.getText();
            if (existing == null && pwd.isEmpty()) {
                errorLabel.setText("❌ Le mot de passe est obligatoire pour un nouvel utilisateur.");
                event.consume(); return;
            }
            if (!pwd.isEmpty() && !pwd.equals(confirmPwd.getText())) {
                errorLabel.setText("❌ Les mots de passe ne correspondent pas.");
                event.consume(); return;
            }
            if (!pwd.isEmpty() && pwd.length() < 6) {
                errorLabel.setText("❌ Mot de passe trop court (minimum 6 caractères).");
                event.consume();
            }
        });

        dialog.setResultConverter(btn -> {
            if (btn == saveBtn) {
                UserRequest req = new UserRequest();
                req.setUsername(usernameField.getText().trim());
                req.setFullName(fullNameField.getText().trim());
                req.setEmail(emailField.getText().trim());
                req.setPhone(phoneField.getText().trim());
                req.setRole(roleCombo.getValue());
                if (!pwdField.getText().isEmpty()) req.setPassword(pwdField.getText());
                return req;
            }
            return null;
        });

        Optional<UserRequest> result = dialog.showAndWait();
        result.ifPresent(req -> {
            try {
                if (existing == null) {
                    User user = User.builder()
                            .username(req.getUsername())
                            .fullName(req.getFullName())
                            .email(req.getEmail())
                            .phone(req.getPhone())
                            .role(req.getRole())
                            .password(passwordEncoder.encode(req.getPassword()))
                            .enabled(true)
                            .build();
                    userRepository.save(user);
                } else {
                    existing.setFullName(req.getFullName());
                    existing.setEmail(req.getEmail());
                    existing.setPhone(req.getPhone());
                    existing.setRole(req.getRole());
                    if (req.getPassword() != null && !req.getPassword().isEmpty()) {
                        existing.setPassword(passwordEncoder.encode(req.getPassword()));
                    }
                    userRepository.save(existing);
                }
                loadUsers();
                new Alert(Alert.AlertType.INFORMATION,
                        existing == null ? "Utilisateur créé avec succès!" : "Utilisateur modifié avec succès!"
                ).showAndWait();
            } catch (Exception ex) {
                new Alert(Alert.AlertType.ERROR, "Erreur: " + ex.getMessage()).showAndWait();
            }
        });
    }

    private void toggleUserStatus(User user) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle(user.isEnabled() ? "Désactiver l'utilisateur" : "Activer l'utilisateur");
        confirm.setContentText((user.isEnabled() ? "Désactiver" : "Activer") + " l'utilisateur: " + user.getUsername() + " ?");
        confirm.showAndWait().filter(b -> b == ButtonType.OK).ifPresent(b -> {
            user.setEnabled(!user.isEnabled());
            userRepository.save(user);
            loadUsers();
        });
    }

    private void resetPassword(User user) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Réinitialiser le mot de passe");
        dialog.setHeaderText("Nouveau mot de passe pour: " + user.getUsername());
        dialog.setContentText("Nouveau mot de passe:");
        dialog.showAndWait().ifPresent(newPwd -> {
            if (newPwd.length() < 6) {
                new Alert(Alert.AlertType.ERROR, "Mot de passe trop court (minimum 6 caractères).").showAndWait();
                return;
            }
            user.setPassword(passwordEncoder.encode(newPwd));
            userRepository.save(user);
            new Alert(Alert.AlertType.INFORMATION, "Mot de passe réinitialisé avec succès!").showAndWait();
        });
    }
}
