package com.ndagani.pos.dao;

import com.ndagani.pos.config.Databaseconnection;
import com.ndagani.pos.model.DailySaleReportRow;
import com.ndagani.pos.model.ProductDailySalesReportRow;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.model.SaleItem;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of {@link SalesDAO} using {@link PreparedStatement} queries and explicit
 * JDBC transaction management for {@link #saveSale(Sale, List)}.
 */
public class SalesDAOimpl implements SalesDAO {

    /**
     * {@inheritDoc}
     */
    @Override
    public int saveSale(Sale sale, List<SaleItem> items) throws SQLException {
        if (sale == null) {
            throw new IllegalArgumentException("Sale must not be null.");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Sale must contain at least one item.");
        }

        String lockProductSql = "SELECT product_name, stock_quantity FROM Products WHERE product_id = ? FOR UPDATE";
        String insertSaleSql = """
                INSERT INTO Sales (user_id, sale_time, payment_method, mpesa_code, total_amount)
                VALUES (?, ?, ?, ?, ?)
                """;
        String insertItemSql = """
                INSERT INTO Sale_Items (sale_id, product_id, quantity, unit_price, line_total)
                VALUES (?, ?, ?, ?, ?)
                """;
        String decrementStockSql = """
                UPDATE Products
                SET stock_quantity = stock_quantity - ?
                WHERE product_id = ? AND stock_quantity >= ?
                """;

        Connection connection = null;
        boolean originalAutoCommit = true;

        try {
            connection = Databaseconnection.getConnection();
            originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            // 1. Lock and verify stock for every line item before committing any changes.
            try (PreparedStatement lockStmt = connection.prepareStatement(lockProductSql)) {
                for (SaleItem item : items) {
                    if (item.getQuantity() <= 0) {
                        throw new SQLException("Quantity must be greater than zero for product ID " + item.getProductId());
                    }

                    lockStmt.setInt(1, item.getProductId());
                    try (ResultSet rs = lockStmt.executeQuery()) {
                        if (!rs.next()) {
                            throw new SQLException("Product not found with ID: " + item.getProductId());
                        }
                        String productName = rs.getString("product_name");
                        int available = rs.getInt("stock_quantity");
                        if (available < item.getQuantity()) {
                            throw new InsufficientStockException(
                                    "Insufficient stock for " + productName
                                            + " (available: " + available
                                            + ", requested: " + item.getQuantity() + ")."
                            );
                        }
                    }
                }
            }

            // 2. Insert the sale header and retrieve the generated sale_id.
            int saleId;
            try (PreparedStatement saleStmt = connection.prepareStatement(insertSaleSql, Statement.RETURN_GENERATED_KEYS)) {
                saleStmt.setInt(1, sale.getUserId());
                LocalDateTime saleTime = sale.getSaleTime() != null ? sale.getSaleTime() : LocalDateTime.now();
                saleStmt.setTimestamp(2, Timestamp.valueOf(saleTime));
                saleStmt.setString(3, sale.getPaymentMethod());
                if (sale.getMpesaCode() == null || sale.getMpesaCode().isBlank()) {
                    saleStmt.setNull(4, Types.VARCHAR);
                } else {
                    saleStmt.setString(4, sale.getMpesaCode().trim());
                }
                saleStmt.setBigDecimal(5, sale.getTotalAmount());

                saleStmt.executeUpdate();
                try (ResultSet keys = saleStmt.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("Saving sale failed: no sale_id was generated.");
                    }
                    saleId = keys.getInt(1);
                }
            }

            // 3. Insert each sale item and decrement product stock within the same transaction.
            try (PreparedStatement itemStmt = connection.prepareStatement(insertItemSql);
                 PreparedStatement stockStmt = connection.prepareStatement(decrementStockSql)) {

                for (SaleItem item : items) {
                    itemStmt.setInt(1, saleId);
                    itemStmt.setInt(2, item.getProductId());
                    itemStmt.setInt(3, item.getQuantity());
                    itemStmt.setBigDecimal(4, item.getUnitPrice());
                    itemStmt.setBigDecimal(5, item.getLineTotal());
                    itemStmt.executeUpdate();

                    stockStmt.setInt(1, item.getQuantity());
                    stockStmt.setInt(2, item.getProductId());
                    stockStmt.setInt(3, item.getQuantity());
                    int updated = stockStmt.executeUpdate();
                    if (updated != 1) {
                        throw new InsufficientStockException(
                                "Insufficient stock while updating product ID " + item.getProductId()
                        );
                    }
                }
            }

            // 4. Commit only after every statement has succeeded.
            connection.commit();
            return saleId;

        } catch (Exception ex) {
            if (connection != null) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
            }
            if (ex instanceof SQLException sqlEx) {
                throw sqlEx;
            }
            throw new SQLException("Sale transaction failed and was rolled back: " + ex.getMessage(), ex);
        } finally {
            if (connection != null) {
                try {
                    connection.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // Best-effort cleanup before closing
                }
                try {
                    connection.close();
                } catch (SQLException ignored) {
                    // Best-effort close
                }
            }
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<DailySaleReportRow> getSalesByDate(LocalDate date) throws SQLException {
        if (date == null) {
            throw new IllegalArgumentException("Date must not be null.");
        }

        List<DailySaleReportRow> rows = new ArrayList<>();
        String sql = """
                SELECT s.sale_id,
                       s.sale_time,
                       u.username AS cashier_username,
                       s.payment_method,
                       s.mpesa_code,
                       COALESCE(SUM(si.quantity), 0) AS item_count,
                       s.total_amount
                FROM Sales s
                JOIN Users u ON s.user_id = u.user_id
                LEFT JOIN Sale_Items si ON s.sale_id = si.sale_id
                WHERE DATE(s.sale_time) = ?
                GROUP BY s.sale_id, s.sale_time, u.username, s.payment_method, s.mpesa_code, s.total_amount
                ORDER BY s.sale_time DESC, s.sale_id DESC
                """;

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setDate(1, Date.valueOf(date));

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Timestamp ts = result.getTimestamp("sale_time");
                    rows.add(new DailySaleReportRow(
                            result.getInt("sale_id"),
                            ts != null ? ts.toLocalDateTime() : LocalDateTime.now(),
                            result.getString("cashier_username"),
                            result.getString("payment_method"),
                            result.getString("mpesa_code"),
                            result.getInt("item_count"),
                            result.getBigDecimal("total_amount")
                    ));
                }
            }
        }
        return rows;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ProductDailySalesReportRow> getProductSalesByDate(LocalDate date) throws SQLException {
        if (date == null) {
            throw new IllegalArgumentException("Date must not be null.");
        }

        List<ProductDailySalesReportRow> rows = new ArrayList<>();
        String sql = """
                SELECT p.product_id,
                       p.product_name,
                       SUM(si.quantity) AS quantity_sold,
                       SUM(si.line_total) AS amount_earned
                FROM Sales s
                JOIN Sale_Items si ON si.sale_id = s.sale_id
                JOIN Products p ON p.product_id = si.product_id
                WHERE DATE(s.sale_time) = ?
                GROUP BY p.product_id, p.product_name
                ORDER BY p.product_name
                """;

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setDate(1, Date.valueOf(date));

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    rows.add(new ProductDailySalesReportRow(
                            result.getInt("product_id"),
                            result.getString("product_name"),
                            result.getInt("quantity_sold"),
                            result.getBigDecimal("amount_earned")
                    ));
                }
            }
        }
        return rows;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public BigDecimal getDailyTotal(LocalDate date) throws SQLException {
        if (date == null) {
            throw new IllegalArgumentException("Date must not be null.");
        }

        String sql = "SELECT COALESCE(SUM(total_amount), 0.00) AS daily_total FROM Sales WHERE DATE(sale_time) = ?";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setDate(1, Date.valueOf(date));

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    BigDecimal total = result.getBigDecimal("daily_total");
                    return total != null ? total : BigDecimal.ZERO;
                }
            }
        }
        return BigDecimal.ZERO;
    }
}
