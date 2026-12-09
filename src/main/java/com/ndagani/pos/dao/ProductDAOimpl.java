package com.ndagani.pos.dao;

import com.ndagani.pos.config.Databaseconnection;
import com.ndagani.pos.model.Product;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC implementation of {@link ProductDAO} using parameterized {@link PreparedStatement} queries.
 */
public class ProductDAOimpl implements ProductDAO {

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Product> getAllProducts() throws SQLException {
        List<Product> products = new ArrayList<>();
        String sql = "SELECT product_id, product_name, category, price, stock_quantity, reorder_level "
                + "FROM Products ORDER BY product_name ASC";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                products.add(mapProduct(result));
            }
        }
        return products;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Product> searchProducts(String query) throws SQLException {
        if (query == null || query.isBlank()) {
            return getAllProducts();
        }

        List<Product> products = new ArrayList<>();
        String pattern = "%" + query.trim() + "%";
        String sql = "SELECT product_id, product_name, category, price, stock_quantity, reorder_level "
                + "FROM Products "
                + "WHERE product_name LIKE ? OR category LIKE ? "
                + "ORDER BY product_name ASC";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, pattern);
            statement.setString(2, pattern);

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    products.add(mapProduct(result));
                }
            }
        }
        return products;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Product getProductById(int productId) throws SQLException {
        String sql = "SELECT product_id, product_name, category, price, stock_quantity, reorder_level "
                + "FROM Products WHERE product_id = ?";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, productId);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return mapProduct(result);
                }
            }
        }
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int addProduct(Product product) throws SQLException {
        String sql = """
                INSERT INTO Products
                (product_name, category, price, stock_quantity, reorder_level)
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, product.getProductName());
            statement.setString(2, product.getCategory());
            statement.setBigDecimal(3, product.getPrice());
            statement.setInt(4, product.getStockQuantity());
            statement.setInt(5, product.getReorderLevel());

            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
        }

        throw new SQLException("Creating product failed. No ID returned.");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateProduct(Product product) throws SQLException {
        String sql = """
                UPDATE Products
                SET product_name = ?, category = ?, price = ?,
                    stock_quantity = ?, reorder_level = ?
                WHERE product_id = ?
                """;

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, product.getProductName());
            statement.setString(2, product.getCategory());
            statement.setBigDecimal(3, product.getPrice());
            statement.setInt(4, product.getStockQuantity());
            statement.setInt(5, product.getReorderLevel());
            statement.setInt(6, product.getProductId());

            return statement.executeUpdate() > 0;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateProductPrice(int productId, BigDecimal newPrice) throws SQLException {
        String sql = "UPDATE Products SET price = ? WHERE product_id = ?";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setBigDecimal(1, newPrice);
            statement.setInt(2, productId);
            return statement.executeUpdate() > 0;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deleteProduct(int productId) throws SQLException {
        String sql = "DELETE FROM Products WHERE product_id = ?";

        try (Connection connection = Databaseconnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, productId);
            return statement.executeUpdate() > 0;
        }
    }

    private Product mapProduct(ResultSet result) throws SQLException {
        return new Product(
                result.getInt("product_id"),
                result.getString("product_name"),
                result.getString("category"),
                result.getBigDecimal("price"),
                result.getInt("stock_quantity"),
                result.getInt("reorder_level")
        );
    }
}
