package com.ndagani.pos.dao;

import com.ndagani.pos.config.Databaseconnection;
import com.ndagani.pos.config.PasswordUtil;
import com.ndagani.pos.model.Product;
import com.ndagani.pos.model.ProductDailySalesReportRow;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.model.SaleItem;
import com.ndagani.pos.model.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.ArrayList;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class DaoLayerTest {

    private final ProductDAO productDAO = new ProductDAOimpl();
    private final UserDAO userDAO = new UserDAOimpl();
    private final SalesDAO salesDAO = new SalesDAOimpl();

    @Test
    void shouldHaveAtLeastFifteenProductsAcrossFourCategories() throws SQLException {
        List<Product> products = productDAO.getAllProducts();
        assertTrue(products.size() >= 15, "Expected at least 15 products");

        Set<String> categories = products.stream()
                .map(Product::getCategory)
                .collect(Collectors.toSet());
        assertTrue(categories.size() >= 4, "Expected at least 4 distinct categories");

        List<Product> fertilizers = productDAO.searchProducts("Fertilizer");
        assertFalse(fertilizers.isEmpty());
    }

    @Test
    void shouldCrudTemporaryProductWithoutAffectingSeedData() throws SQLException {
        Product temp = new Product(0, "Test Agro Product", "Seeds", new BigDecimal("199.50"), 12, 3);
        int createdId = productDAO.addProduct(temp);
        assertTrue(createdId > 0);

        try {
            Product loaded = productDAO.getProductById(createdId);
            assertNotNull(loaded);
            assertEquals("Test Agro Product", loaded.getProductName());

            loaded.setPrice(new BigDecimal("249.50"));
            loaded.setStockQuantity(20);
            assertTrue(productDAO.updateProduct(loaded));

            Product updated = productDAO.getProductById(createdId);
            assertNotNull(updated);
            assertEquals(new BigDecimal("249.50"), updated.getPrice());
            assertEquals(20, updated.getStockQuantity());
        } finally {
            assertTrue(productDAO.deleteProduct(createdId));
            assertNull(productDAO.getProductById(createdId));
        }
    }

    @Test
    void shouldContainThreeRoleUsersWithValidSaltedHashes() throws SQLException {
        User admin = userDAO.findByUsername("admin");
        User supervisor = userDAO.findByUsername("supervisor");
        User cashier = userDAO.findByUsername("cashier");

        assertNotNull(admin);
        assertNotNull(supervisor);
        assertNotNull(cashier);

        assertEquals("ADMIN", admin.getRole());
        assertEquals("SUPERVISOR", supervisor.getRole());
        assertEquals("CASHIER", cashier.getRole());

        assertTrue(PasswordUtil.verifyPassword("Admin@123", admin.getPasswordHash()));
        assertTrue(PasswordUtil.verifyPassword("Supervisor@123", supervisor.getPasswordHash()));
        assertTrue(PasswordUtil.verifyPassword("Cashier@123", cashier.getPasswordHash()));
    }

    @Test
    void shouldCommitSaleAndDecrementStockAtomicallyThenCleanUp() throws SQLException {
        User cashier = userDAO.findByUsername("cashier");
        assertNotNull(cashier);

        List<Product> products = productDAO.getAllProducts();
        Product first = products.get(0);
        Product second = products.get(1);

        int origStock1 = first.getStockQuantity();
        int origStock2 = second.getStockQuantity();

        BigDecimal line1 = first.getPrice().multiply(BigDecimal.valueOf(2));
        BigDecimal line2 = second.getPrice();
        BigDecimal total = line1.add(line2);

        Sale sale = new Sale(0, cashier.getUserId(), LocalDateTime.now(), "CASH", null, total);
        List<SaleItem> items = List.of(
                new SaleItem(0, first.getProductId(), 2, first.getPrice(), line1),
                new SaleItem(0, second.getProductId(), 1, second.getPrice(), line2)
        );

        int saleId = salesDAO.saveSale(sale, items);
        assertTrue(saleId > 0);

        try {
            assertEquals(origStock1 - 2, productDAO.getProductById(first.getProductId()).getStockQuantity());
            assertEquals(origStock2 - 1, productDAO.getProductById(second.getProductId()).getStockQuantity());
            assertTrue(salesDAO.getDailyTotal(LocalDate.now()).compareTo(total) >= 0);
        } finally {
            cleanupSaleAndRestoreStock(saleId, first.getProductId(), origStock1, second.getProductId(), origStock2);
        }
    }

    @Test
    void shouldRollbackEntireTransactionWhenStockIsInsufficient() throws SQLException {
        User cashier = userDAO.findByUsername("cashier");
        assertNotNull(cashier);

        List<Product> products = productDAO.getAllProducts();
        Product sufficientItem = products.get(0);
        Product insufficientItem = products.get(1);

        int origStock1 = sufficientItem.getStockQuantity();
        int origStock2 = insufficientItem.getStockQuantity();
        int salesBefore = countRows("Sales");
        int itemsBefore = countRows("Sale_Items");

        int impossibleQty = origStock2 + 50;
        BigDecimal line1 = sufficientItem.getPrice();
        BigDecimal line2 = insufficientItem.getPrice().multiply(BigDecimal.valueOf(impossibleQty));
        Sale sale = new Sale(0, cashier.getUserId(), LocalDateTime.now(), "MPESA", "ABC1234567", line1.add(line2));

        List<SaleItem> items = List.of(
                new SaleItem(0, sufficientItem.getProductId(), 1, sufficientItem.getPrice(), line1),
                new SaleItem(0, insufficientItem.getProductId(), impossibleQty, insufficientItem.getPrice(), line2)
        );

        assertThrows(InsufficientStockException.class, () -> salesDAO.saveSale(sale, items));

        assertEquals(origStock1, productDAO.getProductById(sufficientItem.getProductId()).getStockQuantity(),
                "First item stock must remain unchanged after rollback");
        assertEquals(origStock2, productDAO.getProductById(insufficientItem.getProductId()).getStockQuantity(),
                "Second item stock must remain unchanged after rollback");
        assertEquals(salesBefore, countRows("Sales"), "No Sale header should be committed on rollback");
        assertEquals(itemsBefore, countRows("Sale_Items"), "No Sale_Items rows should be committed on rollback");
    }

    @Test
    void shouldRollbackWhenDatabaseConstraintFails() throws SQLException {
        List<Product> products = productDAO.getAllProducts();
        Product product = products.get(0);
        int origStock = product.getStockQuantity();
        int salesBefore = countRows("Sales");

        Sale invalidUserSale = new Sale(0, -9999, LocalDateTime.now(), "CASH", null, product.getPrice());
        List<SaleItem> items = List.of(
                new SaleItem(0, product.getProductId(), 1, product.getPrice(), product.getPrice())
        );

        assertThrows(SQLException.class, () -> salesDAO.saveSale(invalidUserSale, items));
        assertEquals(origStock, productDAO.getProductById(product.getProductId()).getStockQuantity());
        assertEquals(salesBefore, countRows("Sales"));
    }

    @Test
    void shouldAggregateDailySalesByProductUsingHistoricalLineTotals() throws SQLException {
        String suffix = Long.toString(System.nanoTime());
        int soldProductId = productDAO.addProduct(
                new Product(0, "Report Test Sold " + suffix, "Seeds", new BigDecimal("700.00"), 100, 0));
        int otherSoldProductId = productDAO.addProduct(
                new Product(0, "Report Test Other " + suffix, "Seeds", new BigDecimal("900.00"), 100, 0));
        int unsoldProductId = productDAO.addProduct(
                new Product(0, "Report Test Unsold " + suffix, "Seeds", new BigDecimal("1100.00"), 100, 0));
        List<Integer> saleIds = new ArrayList<>();

        try {
            User cashier = userDAO.findByUsername("cashier");
            assertNotNull(cashier);
            LocalDate reportDate = LocalDate.now().minusDays(3);
            LocalDate otherDate = reportDate.minusDays(1);

            saleIds.add(saveTestSale(cashier, reportDate, soldProductId, 2, "10.00"));
            saleIds.add(saveTestSale(cashier, reportDate, soldProductId, 3, "15.00"));
            saleIds.add(saveTestSale(cashier, reportDate, otherSoldProductId, 4, "5.00"));
            saleIds.add(saveTestSale(cashier, otherDate, soldProductId, 7, "99.00"));

            assertTrue(productDAO.updateProductPrice(soldProductId, new BigDecimal("999.00")));

            List<ProductDailySalesReportRow> rows = salesDAO.getProductSalesByDate(reportDate);
            assertEquals(2, rows.size(), "Only products sold on the selected date should appear");

            ProductDailySalesReportRow soldProduct = rows.stream()
                    .filter(row -> row.getProductId() == soldProductId)
                    .findFirst()
                    .orElseThrow();
            assertEquals(5, soldProduct.getQuantitySold());
            assertEquals(new BigDecimal("65.00"), soldProduct.getAmountEarned());

            ProductDailySalesReportRow otherSoldProduct = rows.stream()
                    .filter(row -> row.getProductId() == otherSoldProductId)
                    .findFirst()
                    .orElseThrow();
            assertEquals(4, otherSoldProduct.getQuantitySold());
            assertEquals(new BigDecimal("20.00"), otherSoldProduct.getAmountEarned());
            assertFalse(rows.stream().anyMatch(row -> row.getProductId() == unsoldProductId));

            List<ProductDailySalesReportRow> otherDateRows = salesDAO.getProductSalesByDate(otherDate);
            assertEquals(1, otherDateRows.size());
            assertEquals(soldProductId, otherDateRows.get(0).getProductId());
            assertEquals(7, otherDateRows.get(0).getQuantitySold());
            assertEquals(new BigDecimal("693.00"), otherDateRows.get(0).getAmountEarned());

            assertTrue(salesDAO.getProductSalesByDate(LocalDate.now().plusYears(10)).isEmpty());
        } finally {
            cleanupReportFixtures(saleIds, soldProductId, otherSoldProductId, unsoldProductId);
        }
    }

    @Test
    void shouldRejectNullDateForProductDailyReport() {
        assertThrows(IllegalArgumentException.class, () -> salesDAO.getProductSalesByDate(null));
    }

    private int saveTestSale(User cashier, LocalDate date, int productId, int quantity, String unitPrice)
            throws SQLException {
        BigDecimal price = new BigDecimal(unitPrice);
        BigDecimal lineTotal = price.multiply(BigDecimal.valueOf(quantity));
        Sale sale = new Sale(0, cashier.getUserId(), date.atTime(12, 0), "CASH", null, lineTotal);
        return salesDAO.saveSale(sale, List.of(
                new SaleItem(0, productId, quantity, price, lineTotal)
        ));
    }

    private void cleanupReportFixtures(List<Integer> saleIds, int... productIds) throws SQLException {
        try (Connection conn = Databaseconnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement delItems = conn.prepareStatement("DELETE FROM Sale_Items WHERE sale_id = ?");
                 PreparedStatement delSale = conn.prepareStatement("DELETE FROM Sales WHERE sale_id = ?")) {
                for (int saleId : saleIds) {
                    delItems.setInt(1, saleId);
                    delItems.executeUpdate();
                    delSale.setInt(1, saleId);
                    delSale.executeUpdate();
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
        for (int productId : productIds) {
            assertTrue(productDAO.deleteProduct(productId));
        }
    }

    private int countRows(String tableName) throws SQLException {
        String sql = "SELECT COUNT(*) FROM " + tableName;
        try (Connection conn = Databaseconnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private void cleanupSaleAndRestoreStock(int saleId, int product1Id, int origStock1, int product2Id, int origStock2)
            throws SQLException {
        try (Connection conn = Databaseconnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement delItems = conn.prepareStatement("DELETE FROM Sale_Items WHERE sale_id = ?");
                 PreparedStatement delSale = conn.prepareStatement("DELETE FROM Sales WHERE sale_id = ?");
                 PreparedStatement restoreStock = conn.prepareStatement("UPDATE Products SET stock_quantity = ? WHERE product_id = ?")) {

                delItems.setInt(1, saleId);
                delItems.executeUpdate();

                delSale.setInt(1, saleId);
                delSale.executeUpdate();

                restoreStock.setInt(1, origStock1);
                restoreStock.setInt(2, product1Id);
                restoreStock.executeUpdate();

                restoreStock.setInt(1, origStock2);
                restoreStock.setInt(2, product2Id);
                restoreStock.executeUpdate();

                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }
}
