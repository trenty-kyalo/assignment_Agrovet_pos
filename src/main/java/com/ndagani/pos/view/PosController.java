package com.ndagani.pos.view;

import com.ndagani.pos.backoffice.BackOfficeApp;
import com.ndagani.pos.model.Product;
import com.ndagani.pos.model.User;
import com.ndagani.pos.payment.CashPayment;
import com.ndagani.pos.payment.MpesaPayment;
import com.ndagani.pos.payment.Payment;
import com.ndagani.pos.viewmodel.CartItem;
import com.ndagani.pos.viewmodel.PosViewModel;
import com.ndagani.pos.viewmodel.PosViewModel.CheckoutResult;
import com.ndagani.pos.viewmodel.PosViewModel.QuantityValidationResult;
import com.ndagani.pos.viewmodel.PosViewModel.RmiSyncResult;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.stage.Stage;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * JavaFX FXML controller for {@code pos.fxml}.
 * Binds UI controls to {@link PosViewModel} and executes live product search, checkout,
 * and head-office RMI sync operations on background {@link Task} threads with a connected
 * {@link ProgressIndicator}.
 */
public class PosController {

    private static final String INVALID_CSS_CLASS = "invalid-input";

    @FXML private MenuBar menuBar;
    @FXML private Menu backOfficeMenu;
    @FXML private MenuItem openBackOfficeItem;
    @FXML private Menu syncMenu;
    @FXML private MenuItem syncHeadOfficeItem;
    @FXML private Button openBackOfficeButton;
    @FXML private Button syncHeadOfficeButton;
    @FXML private Label userBadgeLabel;

    @FXML private TextField searchField;
    @FXML private ListView<Product> productListView;
    @FXML private TextField quantityField;
    @FXML private Label quantityValidationLabel;
    @FXML private Button addToCartButton;
    @FXML private Button removeSelectedButton;
    @FXML private Button clearCartButton;

    @FXML private TableView<CartItem> cartTableView;
    @FXML private TableColumn<CartItem, String> colProductName;
    @FXML private TableColumn<CartItem, BigDecimal> colUnitPrice;
    @FXML private TableColumn<CartItem, Number> colQuantity;
    @FXML private TableColumn<CartItem, BigDecimal> colLineTotal;

    @FXML private Label totalLabel;
    @FXML private ToggleGroup paymentToggleGroup;
    @FXML private RadioButton cashRadio;
    @FXML private RadioButton mpesaRadio;
    @FXML private Label paymentInputLabel;
    @FXML private TextField paymentInputField;
    @FXML private Button checkoutButton;

    @FXML private ProgressIndicator progressIndicator;
    @FXML private Label statusLabel;

    private final PosViewModel viewModel = new PosViewModel();
    private User currentUser;
    private Task<List<Product>> activeSearchTask;
    private int activeTaskCount = 0;

    @FXML
    public void initialize() {
        viewModel.searchQueryProperty().bindBidirectional(searchField.textProperty());
        progressIndicator.visibleProperty().bind(viewModel.busyProperty());
        progressIndicator.managedProperty().bind(progressIndicator.visibleProperty());
        statusLabel.textProperty().bind(viewModel.statusMessageProperty());

        // Bind total label reactively to PosViewModel.totalAmountProperty()
        totalLabel.textProperty().bind(
                Bindings.createStringBinding(
                        () -> String.format("Total: KES %,.2f", viewModel.getTotalAmount()),
                        viewModel.totalAmountProperty()
                )
        );

        // Bind Product ListView directly to the live FilteredList in PosViewModel
        productListView.setItems(viewModel.getFilteredProducts());
        productListView.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Product product, boolean empty) {
                super.updateItem(product, empty);
                if (empty || product == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(String.format("%s [%s] — KES %,.2f (Stock: %d)",
                            product.getProductName(),
                            product.getCategory(),
                            product.getPrice(),
                            product.getStockQuantity()));
                    if (product.getStockQuantity() <= product.getReorderLevel()) {
                        setStyle("-fx-text-fill: #c62828; -fx-font-weight: bold;");
                    } else {
                        setStyle("");
                    }
                }
            }
        });

        // Live search listener: filters immediately via FilteredList and refreshes from DB via Task
        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            viewModel.updateSearchFilter(newVal);
            searchProductsAsync(newVal, false);
        });

        // Configure Cart TableView
        cartTableView.setItems(viewModel.getCartItems());
        colProductName.setCellValueFactory(cell -> cell.getValue().productNameProperty());
        colUnitPrice.setCellValueFactory(cell -> cell.getValue().unitPriceProperty());
        colQuantity.setCellValueFactory(cell -> cell.getValue().quantityProperty());
        colLineTotal.setCellValueFactory(cell -> cell.getValue().lineTotalProperty());

        colUnitPrice.setCellFactory(col -> moneyCell());
        colLineTotal.setCellFactory(col -> moneyCell());

        // Quantity validation listeners (shows red border for invalid quantity)
        quantityField.textProperty().addListener((obs, oldVal, newVal) -> validateQuantityInput());
        productListView.getSelectionModel().selectedItemProperty().addListener((obs, oldVal, newVal) -> validateQuantityInput());

        // Payment toggle UI prompt switching
        paymentToggleGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == mpesaRadio) {
                paymentInputLabel.setText("M-Pesa Code (10 chars):");
                paymentInputField.setPromptText("e.g. SHK7X9M2Q1");
            } else {
                paymentInputLabel.setText("Cash Tendered (KES):");
                paymentInputField.setPromptText("e.g. 5000");
            }
            paymentInputField.clear();
        });

        // Disable checkout/sync actions cleanly while background tasks are running
        checkoutButton.disableProperty().bind(viewModel.busyProperty().or(Bindings.isEmpty(viewModel.getCartItems())));
        addToCartButton.disableProperty().bind(viewModel.busyProperty());
        syncHeadOfficeButton.disableProperty().bind(viewModel.busyProperty());
        cartTableView.disableProperty().bind(viewModel.busyProperty());
        removeSelectedButton.disableProperty().bind(viewModel.busyProperty());
        clearCartButton.disableProperty().bind(viewModel.busyProperty());
        quantityField.disableProperty().bind(viewModel.busyProperty());
        paymentInputField.disableProperty().bind(viewModel.busyProperty());
        cashRadio.disableProperty().bind(viewModel.busyProperty());
        mpesaRadio.disableProperty().bind(viewModel.busyProperty());

        searchProductsAsync("", true);
    }

    /**
     * Configures role-specific menus and header action buttons for the authenticated user.
     *
     * @param user authenticated user from login screen
     */
    public void setCurrentUser(User user) {
        this.currentUser = user;
        String role = user.getRole() != null ? user.getRole().toUpperCase() : "CASHIER";
        userBadgeLabel.setText("Logged in: " + user.getUsername() + " [" + role + "]");

        boolean isAdmin = "ADMIN".equals(role);
        boolean isSupervisorOrAdmin = isAdmin || "SUPERVISOR".equals(role);

        backOfficeMenu.setVisible(isAdmin);
        openBackOfficeItem.setDisable(!isAdmin);
        openBackOfficeButton.setVisible(isAdmin);
        openBackOfficeButton.setManaged(isAdmin);

        syncMenu.setVisible(isSupervisorOrAdmin);
        syncHeadOfficeItem.setDisable(!isSupervisorOrAdmin);
        syncHeadOfficeButton.setVisible(isSupervisorOrAdmin);
        syncHeadOfficeButton.setManaged(isSupervisorOrAdmin);
    }

    @FXML
    private void handleSearch() {
        viewModel.updateSearchFilter(searchField.getText());
        searchProductsAsync(searchField.getText(), false);
    }

    @FXML
    private void handleShowAll() {
        searchField.clear();
        searchProductsAsync("", true);
    }

    @FXML
    private void handleRefreshProducts() {
        searchProductsAsync("", true);
    }

    @FXML
    private void handleAddToCart() {
        Product selected = productListView.getSelectionModel().getSelectedItem();
        QuantityValidationResult validation = viewModel.validateQuantity(quantityField.getText(), selected);

        if (!validation.valid()) {
            applyQuantityInvalidStyle(validation.message());
            return;
        }

        clearQuantityInvalidStyle();
        viewModel.addToCart(selected, validation.quantity());
        quantityField.clear();
        viewModel.statusMessageProperty().set("Added " + validation.quantity() + " x " + selected.getProductName());
    }

    @FXML
    private void handleRemoveSelected() {
        CartItem selected = cartTableView.getSelectionModel().getSelectedItem();
        if (selected != null) {
            viewModel.removeCartItem(selected);
            validateQuantityInput();
        }
    }

    @FXML
    private void handleClearCart() {
        viewModel.clearCart();
        validateQuantityInput();
        viewModel.statusMessageProperty().set("Cart cleared.");
    }

    @FXML
    private void handleCheckout() {
        if (viewModel.busyProperty().get()) {
            return;
        }
        if (viewModel.getCartItems().isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Empty Cart", "Add items to the cart before checking out.");
            return;
        }

        // Build polymorphic Payment reference based on selected payment method
        Payment payment;
        try {
            if (mpesaRadio.isSelected()) {
                payment = new MpesaPayment(paymentInputField.getText());
            } else {
                String rawCash = paymentInputField.getText();
                if (rawCash == null || rawCash.trim().isEmpty()) {
                    throw new IllegalArgumentException("Enter cash tendered amount.");
                }
                double cashTendered = Double.parseDouble(rawCash.trim());
                payment = new CashPayment(cashTendered);
            }
        } catch (NumberFormatException ex) {
            showAlert(Alert.AlertType.ERROR, "Invalid Payment Input", "Enter a valid numeric cash amount.");
            return;
        } catch (IllegalArgumentException ex) {
            showAlert(Alert.AlertType.ERROR, "Invalid Payment Input", ex.getMessage());
            return;
        }

        List<CartItem> cartSnapshot = List.copyOf(viewModel.getCartItems());
        viewModel.statusMessageProperty().set("Processing checkout...");

        Task<CheckoutResult> checkoutTask = new Task<>() {
            @Override
            protected CheckoutResult call() throws Exception {
                updateProgress(ProgressIndicator.INDETERMINATE_PROGRESS, 1);
                CheckoutResult result = viewModel.processCheckout(currentUser, payment, cartSnapshot);
                updateProgress(1, 1);
                return result;
            }
        };

        beginTaskProgress(checkoutTask);

        checkoutTask.setOnSucceeded(event -> {
            endTaskProgress();
            CheckoutResult result = checkoutTask.getValue();
            viewModel.clearCart();
            paymentInputField.clear();
            viewModel.statusMessageProperty().set("Sale #" + result.saleId() + " completed successfully.");

            showAlert(Alert.AlertType.INFORMATION,
                    "Sale Completed (Sale #" + result.saleId() + ")",
                    result.receipt().formatText());
            searchProductsAsync("", true);
        });

        checkoutTask.setOnFailed(event -> {
            endTaskProgress();
            Throwable ex = checkoutTask.getException();
            String message = ex != null && ex.getMessage() != null && !ex.getMessage().isBlank()
                    ? ex.getMessage()
                    : "Checkout could not be completed. Please retry.";
            viewModel.statusMessageProperty().set("Checkout rolled back: " + message);

            showAlert(Alert.AlertType.ERROR,
                    "Checkout Failed (Transaction Rolled Back)",
                    message);
            searchProductsAsync("", true);
        });

        checkoutTask.setOnCancelled(event -> {
            endTaskProgress();
            viewModel.statusMessageProperty().set("Checkout cancelled. Cart retained; verify the sale before retrying.");
        });

        startAtNextPulse(() -> startDaemonThread(checkoutTask, "pos-checkout-thread"));
    }

    @FXML
    private void handleOpenBackOffice() {
        if (currentUser == null || !"ADMIN".equalsIgnoreCase(currentUser.getRole())) {
            showAlert(Alert.AlertType.WARNING, "Access Denied", "Only ADMIN users can open Back-Office.");
            return;
        }
        viewModel.statusMessageProperty().set("Opening Back-Office Manager...");
        BackOfficeApp.launch(currentUser, error -> Platform.runLater(() -> {
            viewModel.statusMessageProperty().set("Failed to launch Back-Office.");
            showAlert(Alert.AlertType.ERROR, "Back-Office Launch Error", error.getMessage());
        }));
    }

    @FXML
    private void handleSyncHeadOffice() {
        if (currentUser == null
                || (!"ADMIN".equalsIgnoreCase(currentUser.getRole())
                && !"SUPERVISOR".equalsIgnoreCase(currentUser.getRole()))) {
            showAlert(Alert.AlertType.WARNING, "Access Denied", "Only SUPERVISOR or ADMIN can sync with Head Office.");
            return;
        }

        viewModel.statusMessageProperty().set("Synchronizing with Head Office...");

        Task<RmiSyncResult> syncTask = new Task<>() {
            @Override
            protected RmiSyncResult call() throws Exception {
                updateProgress(ProgressIndicator.INDETERMINATE_PROGRESS, 1);
                RmiSyncResult result = viewModel.syncWithHeadOffice("NDAGANI-01", LocalDate.now());
                updateProgress(1, 1);
                return result;
            }
        };

        beginTaskProgress(syncTask);

        syncTask.setOnSucceeded(event -> {
            endTaskProgress();
            RmiSyncResult result = syncTask.getValue();
            if (!result.online()) {
                viewModel.statusMessageProperty().set("Head office offline");
                showAlert(
                        Alert.AlertType.WARNING,
                        "Head Office Offline",
                        "Head office offline"
                );
            } else {
                viewModel.statusMessageProperty().set(result.message());
                searchProductsAsync("", true);
                showAlert(Alert.AlertType.INFORMATION, "Head Office Sync Complete", result.message());
            }
        });

        syncTask.setOnFailed(event -> {
            endTaskProgress();
            Throwable ex = syncTask.getException();
            String msg = ex != null ? ex.getMessage() : "Sync error.";
            viewModel.statusMessageProperty().set("Sync failed due to local database error.");
            showAlert(Alert.AlertType.ERROR, "Synchronization Error", msg);
        });

        startDaemonThread(syncTask, "pos-rmi-sync-thread");
    }

    @FXML
    private void handleLogout() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/login.fxml"));
            Parent root = loader.load();
            Scene scene = new Scene(root, 460, 390);
            scene.getStylesheets().add(getClass().getResource("/css/pos.css").toExternalForm());

            Stage stage = (Stage) menuBar.getScene().getWindow();
            stage.setTitle("Ndagani Agrovet POS — Login");
            stage.setScene(scene);
            stage.centerOnScreen();
        } catch (IOException e) {
            showAlert(Alert.AlertType.ERROR, "Navigation Error", "Could not return to login screen: " + e.getMessage());
        }
    }

    @FXML
    private void handleExit() {
        Platform.exit();
    }

    private void searchProductsAsync(String query, boolean fullCatalogReload) {
        if (activeSearchTask != null && activeSearchTask.isRunning()) {
            activeSearchTask.cancel(false);
        }

        String effectiveQuery = fullCatalogReload ? "" : (query == null ? "" : query);
        viewModel.statusMessageProperty().set(
                effectiveQuery.isBlank() ? "Loading products..." : "Searching products for \"" + effectiveQuery.trim() + "\"..."
        );

        Task<List<Product>> searchTask = new Task<>() {
            @Override
            protected List<Product> call() throws Exception {
                updateProgress(ProgressIndicator.INDETERMINATE_PROGRESS, 1);
                List<Product> results = viewModel.fetchProducts(effectiveQuery);
                updateProgress(1, 1);
                return results;
            }
        };
        activeSearchTask = searchTask;

        beginTaskProgress(searchTask);

        searchTask.setOnSucceeded(event -> {
            endTaskProgress();
            List<Product> results = searchTask.getValue();
            if (fullCatalogReload) {
                viewModel.setProducts(results);
                viewModel.updateSearchFilter(searchField.getText());
            } else {
                viewModel.applySearchResults(effectiveQuery, results);
            }
            int visibleCount = viewModel.getFilteredProducts().size();
            viewModel.statusMessageProperty().set("Showing " + visibleCount + " product(s).");
            validateQuantityInput();
        });

        searchTask.setOnCancelled(event -> endTaskProgress());

        searchTask.setOnFailed(event -> {
            endTaskProgress();
            Throwable ex = searchTask.getException();
            String msg = ex != null ? ex.getMessage() : "Unable to load products.";
            viewModel.statusMessageProperty().set("Database error loading products.");
            showAlert(Alert.AlertType.ERROR, "Database Error", msg);
        });

        startDaemonThread(searchTask, "pos-product-search-thread");
    }

    private void beginTaskProgress(Task<?> task) {
        activeTaskCount++;
        viewModel.busyProperty().set(true);
        progressIndicator.progressProperty().unbind();
        progressIndicator.progressProperty().bind(task.progressProperty());
    }

    private void endTaskProgress() {
        activeTaskCount = Math.max(0, activeTaskCount - 1);
        if (activeTaskCount == 0) {
            progressIndicator.progressProperty().unbind();
            progressIndicator.setProgress(0);
            viewModel.busyProperty().set(false);
        }
    }

    private void startDaemonThread(Runnable runnable, String name) {
        Thread thread = new Thread(runnable, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void startAtNextPulse(Runnable action) {
        AnimationTimer pulseBarrier = new AnimationTimer() {
            @Override
            public void handle(long now) {
                stop();
                action.run();
            }
        };
        pulseBarrier.start();
    }

    private void validateQuantityInput() {
        String text = quantityField.getText();
        Product selected = productListView.getSelectionModel().getSelectedItem();

        if (text == null || text.isEmpty()) {
            clearQuantityInvalidStyle();
            return;
        }

        QuantityValidationResult result = viewModel.validateQuantity(text, selected);
        if (result.valid()) {
            clearQuantityInvalidStyle();
        } else {
            applyQuantityInvalidStyle(result.message());
        }
    }

    private void applyQuantityInvalidStyle(String message) {
        if (!quantityField.getStyleClass().contains(INVALID_CSS_CLASS)) {
            quantityField.getStyleClass().add(INVALID_CSS_CLASS);
        }
        quantityValidationLabel.setText(message);
    }

    private void clearQuantityInvalidStyle() {
        quantityField.getStyleClass().remove(INVALID_CSS_CLASS);
        quantityValidationLabel.setText("");
    }

    private TableCell<CartItem, BigDecimal> moneyCell() {
        return new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : String.format("KES %,.2f", item));
            }
        };
    }

    private void showAlert(Alert.AlertType type, String title, String content) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}
