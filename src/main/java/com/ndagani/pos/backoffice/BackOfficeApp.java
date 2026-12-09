package com.ndagani.pos.backoffice;

import com.ndagani.pos.dao.ProductDAO;
import com.ndagani.pos.dao.ProductDAOimpl;
import com.ndagani.pos.dao.SalesDAO;
import com.ndagani.pos.dao.SalesDAOimpl;
import com.ndagani.pos.model.Product;
import com.ndagani.pos.model.User;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Swing Back-Office desktop application for Admin inventory management and daily sales reporting.
 * Always constructed and displayed on the Swing Event Dispatch Thread (EDT) via {@link SwingUtilities#invokeLater}.
 */
public class BackOfficeApp extends JFrame {

    private static final String[] CATEGORIES = {
            "Fertilizers", "Seeds", "Animal Feeds", "Animal Health"
    };
    private static BackOfficeApp activeInstance;

    private final ProductDAO productDAO;
    private final SalesDAO salesDAO;

    // Product form fields (GridBagLayout)
    private final JTextField idField = new JTextField(8);
    private final JTextField nameField = new JTextField(20);
    private final JComboBox<String> categoryCombo = new JComboBox<>(CATEGORIES);
    private final JTextField priceField = new JTextField(10);
    private final JTextField stockField = new JTextField(8);
    private final JTextField reorderField = new JTextField(8);

    private final JButton addButton = new JButton("Add Product");
    private final JButton updateButton = new JButton("Update Product");
    private final JButton deleteButton = new JButton("Delete Product");
    private final JButton clearButton = new JButton("Clear");

    // Inventory table
    private final DefaultTableModel productTableModel = new DefaultTableModel(
            new Object[]{"ID", "Product Name", "Category", "Price", "Stock", "Reorder Level"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable productTable = new JTable(productTableModel);

    // Daily sales report components
    private final JTabbedPane tabbedPane = new JTabbedPane();
    private final JTextField reportDateField = new JTextField(LocalDate.now().toString(), 12);
    private final JLabel reportSummaryLabel = new JLabel("Products: 0 | Units sold: 0 | Revenue: KES 0.00");
    private final DefaultTableModel salesTableModel = new DefaultTableModel(
            new Object[]{"Product", "Quantity Sold", "Amount Earned"}, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable salesTable = new JTable(salesTableModel);

    // Status bar
    private final JLabel statusLabel = new JLabel("Ready");
    private final JProgressBar progressBar = new JProgressBar(0, 100);

    public BackOfficeApp(User currentUser, boolean exitOnClose) {
        this(currentUser, exitOnClose, new ProductDAOimpl(), new SalesDAOimpl());
    }

    public BackOfficeApp(User currentUser, boolean exitOnClose, ProductDAO productDAO, SalesDAO salesDAO) {
        this.productDAO = productDAO;
        this.salesDAO = salesDAO;

        String staffName = currentUser != null ? currentUser.getUsername() + " (" + currentUser.getRole() + ")" : "ADMIN";
        setTitle("Ndagani Agrovet Back-Office — " + staffName);
        setDefaultCloseOperation(exitOnClose ? JFrame.EXIT_ON_CLOSE : JFrame.DISPOSE_ON_CLOSE);
        setSize(980, 660);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(10, 10));

        setJMenuBar(createMenuBar());
        add(createProductFormPanel(), BorderLayout.NORTH);
        add(createCenterTabs(), BorderLayout.CENTER);
        add(createStatusBar(), BorderLayout.SOUTH);

        loadProductsInBackground(true);
    }

    /**
     * Launches (or brings to front) the Back-Office window on the Swing EDT for an ADMIN user.
     * Prevents duplicate windows when clicked multiple times.
     *
     * @param user authenticated user from the JavaFX POS session
     */
    public static void launch(User user) {
        launch(user, null);
    }

    /**
     * Launches (or brings to front) the Back-Office window on the Swing EDT for an ADMIN user,
     * notifying {@code onError} if construction or display fails.
     *
     * @param user    authenticated user from the JavaFX POS session
     * @param onError optional error callback when launch fails
     */
    public static void launch(User user, Consumer<Throwable> onError) {
        SwingUtilities.invokeLater(() -> {
            try {
                if (user == null || !"ADMIN".equalsIgnoreCase(user.getRole())) {
                    JOptionPane.showMessageDialog(
                            null,
                            "Access denied. Only ADMIN users may open the Back-Office Manager.",
                            "Authorization Error",
                            JOptionPane.ERROR_MESSAGE
                    );
                    return;
                }

                if (activeInstance != null && activeInstance.isDisplayable()) {
                    if ((activeInstance.getExtendedState() & JFrame.ICONIFIED) != 0) {
                        activeInstance.setExtendedState(JFrame.NORMAL);
                    }
                    activeInstance.setVisible(true);
                    activeInstance.toFront();
                    activeInstance.requestFocus();
                    activeInstance.loadProductsInBackground(true);
                    return;
                }

                BackOfficeApp frame = new BackOfficeApp(user, false);
                activeInstance = frame;
                frame.addWindowListener(new WindowAdapter() {
                    @Override
                    public void windowClosed(WindowEvent e) {
                        if (activeInstance == frame) {
                            activeInstance = null;
                        }
                    }
                });
                frame.setVisible(true);
                frame.toFront();
                frame.requestFocus();
            } catch (Throwable ex) {
                if (onError != null) {
                    onError.accept(ex);
                } else {
                    JOptionPane.showMessageDialog(
                            null,
                            "Could not open Back-Office Manager: " + ex.getMessage(),
                            "Launch Error",
                            JOptionPane.ERROR_MESSAGE
                    );
                }
            }
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            BackOfficeApp frame = new BackOfficeApp(null, true);
            frame.setVisible(true);
        });
    }

    private JMenuBar createMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu("File");
        JMenuItem refreshItem = new JMenuItem("Refresh Products");
        refreshItem.addActionListener(e -> loadProductsInBackground(false));
        JMenuItem exitItem = new JMenuItem("Close Back-Office");
        exitItem.addActionListener(e -> dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING)));
        fileMenu.add(refreshItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        JMenu reportsMenu = new JMenu("Reports");
        JMenuItem dailyReportItem = new JMenuItem("Daily Sales Report");
        dailyReportItem.addActionListener(e -> {
            tabbedPane.setSelectedIndex(1);
            triggerDailyReportLoad();
        });
        reportsMenu.add(dailyReportItem);

        JMenu helpMenu = new JMenu("Help");
        JMenuItem aboutItem = new JMenuItem("About");
        aboutItem.addActionListener(e -> JOptionPane.showMessageDialog(
                this,
                "Ndagani Agrovet Back-Office Manager\nSwing + GridBagLayout + SwingWorker + MariaDB JDBC",
                "About Back-Office",
                JOptionPane.INFORMATION_MESSAGE
        ));
        helpMenu.add(aboutItem);

        menuBar.add(fileMenu);
        menuBar.add(reportsMenu);
        menuBar.add(helpMenu);
        return menuBar;
    }

    private JPanel createProductFormPanel() {
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Product Maintenance (Admin)"));

        idField.setEditable(false);
        idField.setBackground(new Color(240, 240, 240));
        categoryCombo.setEditable(true);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.anchor = GridBagConstraints.WEST;

        // Row 0: ID, Name, Category
        gbc.gridx = 0; gbc.gridy = 0; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0;
        formPanel.add(new JLabel("Product ID:"), gbc);

        gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.2;
        formPanel.add(idField, gbc);

        gbc.gridx = 2; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0;
        formPanel.add(new JLabel("Name:"), gbc);

        gbc.gridx = 3; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.5;
        formPanel.add(nameField, gbc);

        gbc.gridx = 4; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0;
        formPanel.add(new JLabel("Category:"), gbc);

        gbc.gridx = 5; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.3;
        formPanel.add(categoryCombo, gbc);

        // Row 1: Price, Stock, Reorder Level
        gbc.gridx = 0; gbc.gridy = 1; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0;
        formPanel.add(new JLabel("Price (KES):"), gbc);

        gbc.gridx = 1; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.2;
        formPanel.add(priceField, gbc);

        gbc.gridx = 2; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0;
        formPanel.add(new JLabel("Stock Qty:"), gbc);

        gbc.gridx = 3; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.3;
        formPanel.add(stockField, gbc);

        gbc.gridx = 4; gbc.fill = GridBagConstraints.NONE; gbc.weightx = 0;
        formPanel.add(new JLabel("Reorder Level:"), gbc);

        gbc.gridx = 5; gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 0.3;
        formPanel.add(reorderField, gbc);

        // Row 2: Action buttons
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttonRow.add(addButton);
        buttonRow.add(updateButton);
        buttonRow.add(deleteButton);
        buttonRow.add(clearButton);

        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 6;
        gbc.fill = GridBagConstraints.HORIZONTAL; gbc.weightx = 1.0;
        formPanel.add(buttonRow, gbc);

        addButton.addActionListener(e -> handleAddProduct());
        updateButton.addActionListener(e -> handleUpdateProduct());
        deleteButton.addActionListener(e -> handleDeleteProduct());
        clearButton.addActionListener(e -> clearForm());

        return formPanel;
    }

    private JTabbedPane createCenterTabs() {
        // Tab 1: Inventory Table
        productTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        productTable.setRowHeight(24);
        productTable.getColumnModel().getColumn(0).setPreferredWidth(50);
        productTable.getColumnModel().getColumn(1).setPreferredWidth(230);
        productTable.getColumnModel().getColumn(2).setPreferredWidth(140);
        productTable.getColumnModel().getColumn(3).setCellRenderer(new KesPriceRenderer());
        productTable.getColumnModel().getColumn(4).setCellRenderer(new LowStockCellRenderer());
        productTable.getColumnModel().getColumn(5).setCellRenderer(new LowStockCellRenderer());

        productTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                populateFormFromSelectedRow();
            }
        });

        JPanel inventoryPanel = new JPanel(new BorderLayout(6, 6));
        inventoryPanel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        inventoryPanel.add(new JScrollPane(productTable), BorderLayout.CENTER);
        tabbedPane.addTab("Products Inventory", inventoryPanel);

        // Tab 2: Daily Sales Report
        JPanel reportTop = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        reportTop.add(new JLabel("Date (YYYY-MM-DD):"));
        reportTop.add(reportDateField);
        JButton loadReportBtn = new JButton("Load Daily Sales");
        loadReportBtn.addActionListener(e -> triggerDailyReportLoad());
        reportTop.add(loadReportBtn);
        reportSummaryLabel.setFont(reportSummaryLabel.getFont().deriveFont(Font.BOLD));
        reportTop.add(reportSummaryLabel);

        salesTable.setRowHeight(24);
        salesTable.getColumnModel().getColumn(2).setCellRenderer(new KesPriceRenderer());

        JPanel reportPanel = new JPanel(new BorderLayout(6, 6));
        reportPanel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        reportPanel.add(reportTop, BorderLayout.NORTH);
        reportPanel.add(new JScrollPane(salesTable), BorderLayout.CENTER);
        tabbedPane.addTab("Daily Sales Report", reportPanel);

        return tabbedPane;
    }

    private JPanel createStatusBar() {
        JPanel statusBar = new JPanel(new BorderLayout(10, 0));
        statusBar.setBorder(BorderFactory.createEmptyBorder(4, 10, 6, 10));
        progressBar.setStringPainted(true);
        statusBar.add(statusLabel, BorderLayout.CENTER);
        statusBar.add(progressBar, BorderLayout.EAST);
        return statusBar;
    }

    private void loadProductsInBackground() {
        loadProductsInBackground(false);
    }

    private void loadProductsInBackground(boolean chainSalesReport) {
        setBusyState("Loading products...", true);
        productTableModel.setRowCount(0);

        SwingWorker<List<Product>, Product> worker = new SwingWorker<>() {
            @Override
            protected List<Product> doInBackground() throws Exception {
                setProgress(0);
                List<Product> products = productDAO.getAllProducts();
                if (products.isEmpty()) {
                    setProgress(100);
                    return products;
                }
                int total = products.size();
                for (int i = 0; i < total; i++) {
                    publish(products.get(i));
                    setProgress((int) (((i + 1) * 100.0) / total));
                }
                return products;
            }

            @Override
            protected void process(List<Product> chunks) {
                for (Product p : chunks) {
                    productTableModel.addRow(new Object[]{
                            p.getProductId(),
                            p.getProductName(),
                            p.getCategory(),
                            p.getPrice(),
                            p.getStockQuantity(),
                            p.getReorderLevel()
                    });
                }
            }

            @Override
            protected void done() {
                try {
                    List<Product> loaded = get();
                    setBusyState("Loaded " + loaded.size() + " product(s).", false);
                    progressBar.setValue(100);
                    if (chainSalesReport) {
                        loadDailySalesInBackground(LocalDate.now());
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    setBusyState("Product load interrupted.", false);
                } catch (ExecutionException ex) {
                    setBusyState("Failed to load products.", false);
                    showError("Database Error", ex.getCause().getMessage());
                }
            }
        };

        worker.addPropertyChangeListener(evt -> {
            if ("progress".equals(evt.getPropertyName())) {
                progressBar.setIndeterminate(false);
                progressBar.setValue((Integer) evt.getNewValue());
            }
        });
        worker.execute();
    }

    private void triggerDailyReportLoad() {
        String text = reportDateField.getText().trim();
        try {
            LocalDate date = LocalDate.parse(text);
            loadDailySalesInBackground(date);
        } catch (DateTimeParseException ex) {
            showError("Invalid Date", "Enter a valid date in YYYY-MM-DD format.");
        }
    }

    private void loadDailySalesInBackground(LocalDate date) {
        setBusyState("Loading sales report for " + date + "...", true);
        salesTableModel.setRowCount(0);
        reportSummaryLabel.setText("Products: 0 | Units sold: 0 | Revenue: KES 0.00");

        DailySalesReportWorker worker = new DailySalesReportWorker(
                salesDAO,
                date,
                salesTableModel,
                reportSummaryLabel,
                statusLabel,
                progressBar,
                message -> setBusyState(message, false),
                message -> showError("Database Error", message)
        );
        worker.execute();
    }

    private void handleAddProduct() {
        Product parsed = parseProductFromForm(false);
        if (parsed == null) {
            return;
        }

        setBusyState("Adding product...", true);
        new SwingWorker<Integer, Void>() {
            @Override
            protected Integer doInBackground() throws Exception {
                return productDAO.addProduct(parsed);
            }

            @Override
            protected void done() {
                try {
                    int newId = get();
                    clearForm();
                    loadProductsInBackground();
                    setBusyState("Added product #" + newId + ".", false);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    setBusyState("Add cancelled.", false);
                } catch (ExecutionException ex) {
                    setBusyState("Failed to add product.", false);
                    showError("Add Product Error", ex.getCause().getMessage());
                }
            }
        }.execute();
    }

    private void handleUpdateProduct() {
        Product parsed = parseProductFromForm(true);
        if (parsed == null) {
            return;
        }

        setBusyState("Updating product...", true);
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return productDAO.updateProduct(parsed);
            }

            @Override
            protected void done() {
                try {
                    boolean updated = get();
                    if (updated) {
                        loadProductsInBackground();
                        setBusyState("Updated product #" + parsed.getProductId() + ".", false);
                    } else {
                        setBusyState("No matching product found.", false);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    setBusyState("Update cancelled.", false);
                } catch (ExecutionException ex) {
                    setBusyState("Failed to update product.", false);
                    showError("Update Product Error", ex.getCause().getMessage());
                }
            }
        }.execute();
    }

    private void handleDeleteProduct() {
        String idText = idField.getText().trim();
        if (idText.isEmpty()) {
            showError("Selection Required", "Select a product from the table before deleting.");
            return;
        }
        int productId = Integer.parseInt(idText);
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Delete product #" + productId + " (" + nameField.getText().trim() + ")?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        setBusyState("Deleting product...", true);
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return productDAO.deleteProduct(productId);
            }

            @Override
            protected void done() {
                try {
                    boolean deleted = get();
                    if (deleted) {
                        clearForm();
                        loadProductsInBackground();
                        setBusyState("Deleted product #" + productId + ".", false);
                    } else {
                        setBusyState("Product could not be deleted.", false);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    setBusyState("Delete cancelled.", false);
                } catch (ExecutionException ex) {
                    setBusyState("Delete failed (product may have sales history).", false);
                    showError("Delete Product Error", ex.getCause().getMessage());
                }
            }
        }.execute();
    }

    private Product parseProductFromForm(boolean requireId) {
        int id = 0;
        if (requireId) {
            String idText = idField.getText().trim();
            if (idText.isEmpty()) {
                showError("Selection Required", "Select a product row from the table to update.");
                return null;
            }
            id = Integer.parseInt(idText);
        }

        String name = nameField.getText().trim();
        Object catObj = categoryCombo.getEditor().getItem();
        String category = catObj != null ? catObj.toString().trim() : "";

        if (name.isEmpty() || category.isEmpty()) {
            showError("Validation Error", "Product name and category are required.");
            return null;
        }

        try {
            BigDecimal price = new BigDecimal(priceField.getText().trim()).setScale(2, RoundingMode.HALF_UP);
            int stock = Integer.parseInt(stockField.getText().trim());
            int reorder = Integer.parseInt(reorderField.getText().trim());
            if (price.compareTo(BigDecimal.ZERO) < 0 || stock < 0 || reorder < 0) {
                showError("Validation Error", "Price, stock, and reorder level cannot be negative.");
                return null;
            }
            return new Product(id, name, category, price, stock, reorder);
        } catch (NumberFormatException ex) {
            showError("Validation Error", "Enter valid numbers for price, stock quantity, and reorder level.");
            return null;
        }
    }

    private void populateFormFromSelectedRow() {
        int row = productTable.getSelectedRow();
        if (row < 0) {
            return;
        }
        idField.setText(String.valueOf(productTableModel.getValueAt(row, 0)));
        nameField.setText(String.valueOf(productTableModel.getValueAt(row, 1)));
        categoryCombo.setSelectedItem(String.valueOf(productTableModel.getValueAt(row, 2)));
        priceField.setText(String.valueOf(productTableModel.getValueAt(row, 3)));
        stockField.setText(String.valueOf(productTableModel.getValueAt(row, 4)));
        reorderField.setText(String.valueOf(productTableModel.getValueAt(row, 5)));
    }

    private void clearForm() {
        idField.setText("");
        nameField.setText("");
        categoryCombo.setSelectedIndex(0);
        priceField.setText("");
        stockField.setText("");
        reorderField.setText("");
        productTable.clearSelection();
    }

    private void setBusyState(String message, boolean busy) {
        statusLabel.setText(message);
        progressBar.setIndeterminate(busy);
        if (!busy) {
            progressBar.setValue(0);
        }
    }

    private void showError(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Formats a monetary {@link BigDecimal} value using Kenyan Shillings prefix.
     *
     * @param amount amount to format
     * @return formatted string such as {@code KES 4,200.00}
     */
    public static String formatKes(BigDecimal amount) {
        if (amount == null) {
            return "KES 0.00";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return "KES " + nf.format(amount);
    }

    /**
     * Custom {@code TableCellRenderer} that formats numeric prices as {@code KES #,##0.00}.
     */
    static class KesPriceRenderer extends DefaultTableCellRenderer {
        KesPriceRenderer() {
            setHorizontalAlignment(SwingConstants.RIGHT);
        }

        @Override
        protected void setValue(Object value) {
            if (value instanceof BigDecimal bd) {
                setText(formatKes(bd));
            } else if (value instanceof Number n) {
                setText(formatKes(BigDecimal.valueOf(n.doubleValue())));
            } else {
                super.setValue(value);
            }
        }
    }

    /**
     * Custom {@code TableCellRenderer} that renders low-stock quantities in red text
     * whenever {@code stock_quantity <= reorder_level}.
     */
    static class LowStockCellRenderer extends DefaultTableCellRenderer {
        LowStockCellRenderer() {
            setHorizontalAlignment(SwingConstants.RIGHT);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Component comp = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);

            int modelRow = table.convertRowIndexToModel(row);
            int stock = ((Number) table.getModel().getValueAt(modelRow, 4)).intValue();
            int reorder = ((Number) table.getModel().getValueAt(modelRow, 5)).intValue();

            if (!isSelected) {
                if (stock <= reorder) {
                    comp.setForeground(Color.RED);
                    comp.setFont(comp.getFont().deriveFont(Font.BOLD));
                } else {
                    comp.setForeground(table.getForeground());
                    comp.setFont(comp.getFont().deriveFont(Font.PLAIN));
                }
            }
            return comp;
        }
    }
}
