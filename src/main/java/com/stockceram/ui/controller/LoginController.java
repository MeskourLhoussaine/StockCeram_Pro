package com.stockceram.ui.controller;

import com.stockceram.entity.User;
import com.stockceram.repository.UserRepository;
import com.stockceram.ui.util.SessionManager;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@Slf4j
public class LoginController {

    @Autowired
    private AuthenticationManager authenticationManager;
    @Autowired
    private UserRepository userRepository;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Button loginButton;
    @FXML private Label errorLabel;

    @FXML
    public void initialize() {
        errorLabel.setVisible(false);
        // Bind Enter key
        passwordField.setOnAction(this::handleLogin);
    }

    @FXML
    public void handleLogin(ActionEvent event) {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Veuillez saisir votre nom d'utilisateur et mot de passe.");
            return;
        }

        loginButton.setDisable(true);
        loginButton.setText("Connexion en cours...");
        errorLabel.setVisible(false);

        Task<Authentication> loginTask = new Task<>() {
            @Override
            protected Authentication call() throws Exception {
                return authenticationManager.authenticate(
                        new UsernamePasswordAuthenticationToken(username, password)
                );
            }
        };

        loginTask.setOnSucceeded(e -> Platform.runLater(() -> {
            Authentication auth = loginTask.getValue();
            SecurityContextHolder.getContext().setAuthentication(auth);

            userRepository.findByUsername(username).ifPresent(user -> {
                SessionManager.setCurrentUser(user);
                log.info("User logged in: {} [{}]", user.getUsername(), user.getRole());
                openMainWindow();
            });
        }));

        loginTask.setOnFailed(e -> Platform.runLater(() -> {
            Throwable ex = loginTask.getException();
            if (ex instanceof AuthenticationException) {
                showError("Nom d'utilisateur ou mot de passe incorrect.");
            } else {
                showError("Erreur de connexion. Vérifiez que la base de données est accessible.");
            }
            log.warn("Login failed for user: {}", username, ex);
            loginButton.setDisable(false);
            loginButton.setText("Se connecter");
        }));

        Thread thread = new Thread(loginTask);
        thread.setDaemon(true);
        thread.start();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
    }

    private void openMainWindow() {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/fxml/MainLayout.fxml")
            );
            // Use Spring context for controller injection
            loader.setControllerFactory(
                    clazz -> com.stockceram.StockCeramApplication.getSpringContext().getBean(clazz)
            );
            Parent root = loader.load();

            Stage mainStage = new Stage();
            mainStage.setTitle("StockCeram Pro - " + SessionManager.getCurrentUser().getFullName());
            mainStage.setScene(new Scene(root));
            mainStage.setMaximized(true);
            mainStage.setMinWidth(1200);
            mainStage.setMinHeight(700);

            Scene scene = mainStage.getScene();
            scene.getStylesheets().add(
                    getClass().getResource("/css/main.css").toExternalForm()
            );

            mainStage.show();

            // Close login window
            Stage loginStage = (Stage) loginButton.getScene().getWindow();
            loginStage.close();

        } catch (IOException e) {
            log.error("Error opening main window", e);
            showError("Erreur lors de l'ouverture de l'application.");
            loginButton.setDisable(false);
            loginButton.setText("Se connecter");
        }
    }
}
