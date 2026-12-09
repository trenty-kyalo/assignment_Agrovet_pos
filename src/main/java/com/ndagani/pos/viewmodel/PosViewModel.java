package com.ndagani.pos.viewmodel;

import com.ndagani.pos.dao.ProductDAO;
import com.ndagani.pos.dao.ProductDAOimpl;
import com.ndagani.pos.dao.SalesDAO;
import com.ndagani.pos.dao.SalesDAOimpl;
import com.ndagani.pos.model.Product;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.model.SaleItem;
import com.ndagani.pos.model.User;
import com.ndagani.pos.payment.Payment;
import com.ndagani.pos.payment.Receipt;
import com.ndagani.pos.rmi.HeadOfficeServer;
import com.ndagani.pos.rmi.HeadOfficeService;
import com.ndagani.pos.rmi.PriceUpdate;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * MVVM ViewModel for the JavaFX POS screen.
 * Holds observable product/cart lists, a live {@link FilteredList} for instant search,
 * total amount property, quantity validation, and database/RMI operations executed by
 * background {@code javafx.concurrent.Task} instances.
 */
public class PosViewModel {

    public record QuantityValidationResult(boolean valid, int quantity, String message) {
    }

    public record CheckoutResult(int saleId, Receipt receipt) {
    }

    public record RmiSyncResult(boolean online, int updatedProducts, double submittedTotal, String message) {
    }

    private final ProductDAO productDAO;
    private final SalesDAO salesDAO;

    private final ObservableList<Product> products = FXCollections.observableArrayList();
    private final FilteredList<Product> filteredProducts = new FilteredList<>(products, p -> true);
    private final ObservableList<CartItem> cartItems = FXCollections.observableArrayList();
    private final StringProperty searchQuery = new SimpleStringProperty("");
    private final DoubleProperty totalAmount = new SimpleDoubleProperty(0.0);
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final StringProperty statusMessage = new SimpleStringProperty("");

    public PosViewModel() {
        this(new ProductDAOimpl(), new SalesDAOimpl());
    }

    public PosViewModel(ProductDAO productDAO, SalesDAO salesDAO) {
        this.productDAO = Objects.requireNonNull(productDAO, "productDAO must not be null");
        this.salesDAO = Objects.requireNonNull(salesDAO, "salesDAO must not be null");

        this.searchQuery.addListener((obs, oldVal, newVal) -> updateSearchFilter(newVal));
    }

    /**
     * Updates the {@link FilteredList} predicate immediately as the cashier types.
     *
     * @param query raw search input
     */
    public void updateSearchFilter(String query) {
        if (query == null || query.isBlank()) {
            filteredProducts.setPredicate(product -> true);
            return;
        }
        String normalized = query.trim().toLowerCase(Locale.ROOT);
        filteredProducts.setPredicate(product -> matchesSearch(product, normalized));
    }

    /**
     * Case-insensitive product search matching prefix of product name, prefix of category,
     * or prefix of any word within the product name (e.g., {@code CO} -> {@code Compost Manure},
     * {@code FER} -> {@code Fertilizers} / {@code * Fertilizer}).
     *
     * @param product         product to test
     * @param normalizedQuery trimmed lowercase query string
     * @return {@code true} if the product matches the query
     */
    public static boolean matchesSearch(Product product, String normalizedQuery) {
        if (product == null) {
            return false;
        }
        if (normalizedQuery == null || normalizedQuery.isBlank()) {
            return true;
        }

        String name = product.getProductName() != null
                ? product.getProductName().toLowerCase(Locale.ROOT) : "";
        String category = product.getCategory() != null
                ? product.getCategory().toLowerCase(Locale.ROOT) : "";

        if (name.startsWith(normalizedQuery) || category.startsWith(normalizedQuery)) {
            return true;
        }

        for (String word : name.split("\\s+")) {
            if (word.startsWith(normalizedQuery)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Validates that the quantity text represents a positive whole number that, together with
     * any quantity already in the cart for that product, does not exceed available stock.
     *
     * @param rawInput        text entered by the cashier
     * @param selectedProduct selected product from the product list
     * @return validation result describing validity, parsed integer, and feedback message
     */
    public QuantityValidationResult validateQuantity(String rawInput, Product selectedProduct) {
        if (selectedProduct == null) {
            return new QuantityValidationResult(false, 0, "Select a product first.");
        }
        if (rawInput == null || rawInput.trim().isEmpty()) {
            return new QuantityValidationResult(false, 0, "Enter a whole-number quantity.");
        }

        String trimmed = rawInput.trim();
        int qty;
        try {
            qty = Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            return new QuantityValidationResult(false, 0, "Quantity must be a positive whole number.");
        }

        if (qty <= 0) {
            return new QuantityValidationResult(false, 0, "Quantity must be greater than zero.");
        }

        int existingInCart = cartItems.stream()
                .filter(item -> item.getProductId() == selectedProduct.getProductId())
                .mapToInt(CartItem::getQuantity)
                .sum();

        int available = selectedProduct.getStockQuantity();
        if (existingInCart + qty > available) {
            int remaining = Math.max(0, available - existingInCart);
            return new QuantityValidationResult(
                    false,
                    qty,
                    "Exceeds available stock (" + available + " in stock, " + remaining + " left to add)."
            );
        }

        return new QuantityValidationResult(true, qty, "");
    }

    /**
     * Adds the validated quantity of a product to the cart and recalculates the total property.
     *
     * @param product  product to add
     * @param quantity validated positive quantity
     */
    public void addToCart(Product product, int quantity) {
        QuantityValidationResult validation = validateQuantity(String.valueOf(quantity), product);
        if (!validation.valid()) {
            throw new IllegalArgumentException(validation.message());
        }

        for (CartItem existing : cartItems) {
            if (existing.getProductId() == product.getProductId()) {
                existing.setQuantity(existing.getQuantity() + quantity);
                recalculateTotal();
                return;
            }
        }

        cartItems.add(new CartItem(product, quantity));
        recalculateTotal();
    }

    public void removeCartItem(CartItem item) {
        if (item != null) {
            cartItems.remove(item);
            recalculateTotal();
        }
    }

    public void clearCart() {
        cartItems.clear();
        recalculateTotal();
    }

    public void recalculateTotal() {
        BigDecimal sum = BigDecimal.ZERO;
        for (CartItem item : cartItems) {
            sum = sum.add(item.getLineTotal());
        }
        totalAmount.set(sum.setScale(2, RoundingMode.HALF_UP).doubleValue());
    }

    /**
     * Queries products from the database matching the search text.
     * Intended to be called inside a background {@code javafx.concurrent.Task}.
     *
     * @param query search string
     * @return matching products
     * @throws SQLException if querying fails
     */
    public List<Product> fetchProducts(String query) throws SQLException {
        return productDAO.searchProducts(query);
    }

    /**
     * Replaces the master product list on the JavaFX Application Thread.
     *
     * @param freshProducts full catalog returned by {@link #fetchProducts(String)}
     */
    public void setProducts(List<Product> freshProducts) {
        products.setAll(freshProducts);
    }

    /**
     * Applies background database search results to the master list while keeping non-matching
     * items available so clearing the search restores the complete catalog instantaneously.
     *
     * @param query     search text used for the query
     * @param dbResults fresh products returned from {@link ProductDAO#searchProducts(String)}
     */
    public void applySearchResults(String query, List<Product> dbResults) {
        if (query == null || query.isBlank()) {
            products.setAll(dbResults);
            return;
        }
        if (products.isEmpty()) {
            products.setAll(dbResults);
            return;
        }
        Map<Integer, Product> byId = new LinkedHashMap<>();
        for (Product existing : products) {
            byId.put(existing.getProductId(), existing);
        }
        for (Product fresh : dbResults) {
            byId.put(fresh.getProductId(), fresh);
        }
        products.setAll(byId.values());
        updateSearchFilter(searchQuery.get());
    }

    /**
     * Processes payment polymorphically through {@link Payment#process(double)} and persists
     * the sale transaction atomically through {@link SalesDAO#saveSale(Sale, List)}.
     * Intended to be called inside a background {@code javafx.concurrent.Task}.
     *
     * @param cashier   authenticated staff user
     * @param payment   polymorphic payment instance ({@code CashPayment} or {@code MpesaPayment})
     * @param itemsSnap immutable snapshot of cart items at checkout time
     * @return {@link CheckoutResult} containing the database sale ID and immutable {@link Receipt}
     * @throws SQLException if saving the transaction fails and rolls back
     */
    public CheckoutResult processCheckout(User cashier, Payment payment, List<CartItem> itemsSnap)
            throws SQLException {
        if (cashier == null) {
            throw new IllegalStateException("No authenticated user for checkout.");
        }
        if (payment == null) {
            throw new IllegalArgumentException("Payment method must be selected.");
        }
        if (itemsSnap == null || itemsSnap.isEmpty()) {
            throw new IllegalStateException("Cart is empty.");
        }

        BigDecimal grandTotal = BigDecimal.ZERO;
        List<SaleItem> saleItems = new ArrayList<>(itemsSnap.size());
        for (CartItem cartItem : itemsSnap) {
            grandTotal = grandTotal.add(cartItem.getLineTotal());
            saleItems.add(new SaleItem(
                    0,
                    cartItem.getProductId(),
                    cartItem.getQuantity(),
                    cartItem.getUnitPrice(),
                    cartItem.getLineTotal()
            ));
        }
        grandTotal = grandTotal.setScale(2, RoundingMode.HALF_UP);

        // Polymorphic payment processing returns an immutable Receipt.
        Receipt receipt = payment.process(grandTotal.doubleValue());

        Sale sale = new Sale(
                0,
                cashier.getUserId(),
                receipt.getTimestamp(),
                payment.getPaymentMethod(),
                payment.getReferenceCode(),
                grandTotal
        );

        int saleId = salesDAO.saveSale(sale, saleItems);
        return new CheckoutResult(saleId, receipt);
    }

    /**
     * Synchronizes product prices and daily sales totals with the Head Office RMI server.
     * If the RMI registry or service is unreachable, returns an offline result with message
     * {@code "Head office offline"} so local POS operations can continue uninterrupted.
     *
     * @param branchCode branch identifier (for example {@code "NDAGANI-01"})
     * @param date       business date whose daily total should be submitted
     * @return synchronization outcome
     * @throws SQLException if a local database read or price update fails
     */
    public RmiSyncResult syncWithHeadOffice(String branchCode, LocalDate date) throws SQLException {
        return syncWithHeadOffice(branchCode, date, "localhost", HeadOfficeServer.RMI_PORT);
    }

    /**
     * Synchronizes with a specific RMI host and port (facilitates automated testing).
     */
    public RmiSyncResult syncWithHeadOffice(String branchCode, LocalDate date, String rmiHost, int rmiPort)
            throws SQLException {
        try {
            Registry registry = LocateRegistry.getRegistry(rmiHost, rmiPort);
            HeadOfficeService service = (HeadOfficeService) registry.lookup(HeadOfficeServer.SERVICE_NAME);

            List<PriceUpdate> updates = service.getPriceUpdates();
            int updatedCount = 0;
            for (PriceUpdate update : updates) {
                if (productDAO.updateProductPrice(update.getProductId(), update.getNewPrice())) {
                    updatedCount++;
                }
            }

            BigDecimal dailyTotal = salesDAO.getDailyTotal(date);
            double totalAsDouble = dailyTotal != null ? dailyTotal.doubleValue() : 0.0;
            service.submitDailyTotal(branchCode, date, totalAsDouble);

            return new RmiSyncResult(
                    true,
                    updatedCount,
                    totalAsDouble,
                    String.format("Synced %d price update(s) and submitted daily total KES %,.2f.",
                            updatedCount, totalAsDouble)
            );
        } catch (RemoteException | NotBoundException ex) {
            return new RmiSyncResult(false, 0, 0.0, "Head office offline");
        }
    }

    public ObservableList<Product> getProducts() {
        return products;
    }

    public FilteredList<Product> getFilteredProducts() {
        return filteredProducts;
    }

    public ObservableList<CartItem> getCartItems() {
        return cartItems;
    }

    public StringProperty searchQueryProperty() {
        return searchQuery;
    }

    public double getTotalAmount() {
        return totalAmount.get();
    }

    public DoubleProperty totalAmountProperty() {
        return totalAmount;
    }

    public BooleanProperty busyProperty() {
        return busy;
    }

    public StringProperty statusMessageProperty() {
        return statusMessage;
    }

    public ProductDAO getProductDAO() {
        return productDAO;
    }

    public SalesDAO getSalesDAO() {
        return salesDAO;
    }
}
