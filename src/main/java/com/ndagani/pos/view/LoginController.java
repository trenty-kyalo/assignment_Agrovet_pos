package com.ndagani.pos.view;

import com.ndagani.pos.model.User;
import com.ndagani.pos.viewmodel.LoginViewModel;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.sql.SQLException;

/**
 * JavaFX FXML controller for {@code login.fxml}.
 * Delegates authentication and 30-second lockout tracking to {@link LoginViewModel}.
 */
public class LoginController {

    @FXML
    private TextField usernameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private Button loginButton;

    @FXML
    private Label statusLabel;

    @FXML
    private Label countdownLabel;

    @FXML
    private ProgressIndicator progressIndicator;

    private final LoginViewModel viewModel = new LoginViewModel();
    private Timeline lockoutTimeline;

    @FXML
    public void initialize() {
        viewModel.usernameProperty().bindBidirectional(usernameField.textProperty());
        viewModel.passwordProperty().bindBidirectional(passwordField.textProperty());
        statusLabel.textProperty().bind(viewModel.statusMessageProperty());
        progressIndicator.visibleProperty().bind(viewModel.busyProperty());
        progressIndicator.managedProperty().bind(progressIndicator.visibleProperty());
        loginButton.disableProperty().bind(viewModel.lockedOutProperty().or(viewModel.busyProperty()));

        viewModel.remainingLockSecondsProperty().addListener((obs, oldVal, newVal) -> {
            int seconds = newVal.intValue();
            if (seconds > 0) {
                countdownLabel.setText("Login locked. Try again in " + seconds + " second"
                        + (seconds == 1 ? "" : "s") + ".");
            } else {
                countdownLabel.setText("");
            }
        });
    }

    @FXML
    private void handleLogin() {
        if (viewModel.refreshLockoutState()) {
            return;
        }

        final String enteredUsername = usernameField.getText();
        final String enteredPassword = passwordField.getText();

        viewModel.statusMessageProperty().set("");
        viewModel.busyProperty().set(true);

        Task<User> loginTask = new Task<>() {
            @Override
            protected User call() throws SQLException {
                updateProgress(ProgressIndicator.INDETERMINATE_PROGRESS, 1);
                User result = viewModel.authenticate(enteredUsername, enteredPassword);
                updateProgress(1, 1);
                return result;
            }
        };

        progressIndicator.progressProperty().unbind();
        progressIndicator.progressProperty().bind(loginTask.progressProperty());

        loginTask.setOnSucceeded(event -> {
            progressIndicator.progressProperty().unbind();
            progressIndicator.setProgress(0);
            viewModel.busyProperty().set(false);
            User authenticatedUser = loginTask.getValue();
            if (authenticatedUser != null) {
                stopLockoutTimer();
                openPosScreen(authenticatedUser);
            } else {
                viewModel.statusMessageProperty().set(viewModel.getLastFailureMessage());
                passwordField.clear();
                if (viewModel.refreshLockoutState()) {
                    startLockoutTimer();
                }
            }
        });

        loginTask.setOnFailed(event -> {
            progressIndicator.progressProperty().unbind();
            progressIndicator.setProgress(0);
            viewModel.busyProperty().set(false);
            Throwable ex = loginTask.getException();
            String msg = ex != null ? ex.getMessage() : "Unknown database error";
            viewModel.statusMessageProperty().set("Database error: unable to sign in.");
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Database Error");
            alert.setHeaderText("Could not verify login credentials");
            alert.setContentText(msg);
            alert.showAndWait();
        });

        Thread thread = new Thread(loginTask, "login-auth-thread");
        thread.setDaemon(true);
        thread.start();
    }

    private void startLockoutTimer() {
        stopLockoutTimer();
        lockoutTimeline = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            boolean stillLocked = viewModel.refreshLockoutState();
            if (!stillLocked) {
                viewModel.statusMessageProperty().set("You may try signing in again.");
                stopLockoutTimer();
            }
        }));
        lockoutTimeline.setCycleCount(Timeline.INDEFINITE);
        lockoutTimeline.play();
    }

    private void stopLockoutTimer() {
        if (lockoutTimeline != null) {
            lockoutTimeline.stop();
            lockoutTimeline = null;
        }
    }

    private void openPosScreen(User user) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/pos.fxml"));
            Parent root = loader.load();

            PosController posController = loader.getController();
            posController.setCurrentUser(user);

            Scene scene = new Scene(root, 1080, 680);
            scene.getStylesheets().add(getClass().getResource("/css/pos.css").toExternalForm());

            Stage stage = (Stage) loginButton.getScene().getWindow();
            stage.setTitle("Ndagani Agrovet POS — " + user.getUsername() + " (" + user.getRole() + ")");
            stage.setScene(scene);
            stage.centerOnScreen();
        } catch (IOException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Navigation Error");
            alert.setHeaderText("Failed to open POS window");
            alert.setContentText(e.getMessage());
            alert.showAndWait();
        }
    }
}
