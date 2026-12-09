package com.ndagani.pos.dao;

import com.ndagani.pos.model.DailySaleReportRow;
import com.ndagani.pos.model.ProductDailySalesReportRow;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.model.SaleItem;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * Data Access Object interface for persisting sales transactions and querying daily sales reports.
 */
public interface SalesDAO {

    /**
     * Persists a sale header, all of its line items, and decrements product stock within a single
     * database transaction.
     * <p>
     * Commits only when every insert and stock update succeeds. Rolls back all changes if stock
     * is insufficient or any database operation fails.
     *
     * @param sale  sale header containing cashier ID, payment method, optional M-Pesa code, and total
     * @param items non-empty list of line items belonging to the sale
     * @return generated {@code sale_id}
     * @throws InsufficientStockException if any requested product has insufficient stock
     * @throws SQLException               if a database error occurs and the transaction is rolled back
     */
    int saveSale(Sale sale, List<SaleItem> items) throws SQLException;

    /**
     * Retrieves all completed sales for a specific calendar date, ordered from newest to oldest.
     *
     * @param date report date
     * @return list of {@link DailySaleReportRow} entries for that date
     * @throws SQLException if a database access error occurs
     */
    List<DailySaleReportRow> getSalesByDate(LocalDate date) throws SQLException;

    /**
     * Retrieves product-level quantities and revenue for a specific calendar date.
     * Revenue is based on historical sale-item line totals.
     *
     * @param date report date
     * @return one row per product sold on that date
     * @throws SQLException if a database access error occurs
     */
    List<ProductDailySalesReportRow> getProductSalesByDate(LocalDate date) throws SQLException;

    /**
     * Calculates the total revenue collected on a given calendar date.
     *
     * @param date report date
     * @return sum of {@code total_amount} for that date, or {@link BigDecimal#ZERO} if none
     * @throws SQLException if a database access error occurs
     */
    BigDecimal getDailyTotal(LocalDate date) throws SQLException;
}
