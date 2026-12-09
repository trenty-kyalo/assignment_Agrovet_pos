package com.ndagani.pos.dao;

import com.ndagani.pos.model.Product;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

/**
 * Data Access Object interface for managing products in the {@code Products} table.
 */
public interface ProductDAO {

    /**
     * Retrieves all products ordered by product name.
     *
     * @return list of all products in inventory
     * @throws SQLException if a database access error occurs
     */
    List<Product> getAllProducts() throws SQLException;

    /**
     * Searches products whose name or category matches the supplied query text.
     *
     * @param query search text (empty or null returns all products)
     * @return matching list of products
     * @throws SQLException if a database access error occurs
     */
    List<Product> searchProducts(String query) throws SQLException;

    /**
     * Finds a single product by its primary key.
     *
     * @param productId unique product identifier
     * @return the matching {@link Product}, or {@code null} if not found
     * @throws SQLException if a database access error occurs
     */
    Product getProductById(int productId) throws SQLException;

    /**
     * Inserts a new product and returns its database-generated ID.
     *
     * @param product product details to persist
     * @return generated {@code product_id}
     * @throws SQLException if insertion fails or no key is returned
     */
    int addProduct(Product product) throws SQLException;

    /**
     * Updates all editable fields of an existing product.
     *
     * @param product product containing updated values and valid {@code productId}
     * @return {@code true} if a row was updated
     * @throws SQLException if a database access error occurs
     */
    boolean updateProduct(Product product) throws SQLException;

    /**
     * Updates only the unit price of a specific product (used during head-office price sync).
     *
     * @param productId target product ID
     * @param newPrice  new selling price in KES
     * @return {@code true} if a matching product row was updated
     * @throws SQLException if a database access error occurs
     */
    boolean updateProductPrice(int productId, BigDecimal newPrice) throws SQLException;

    /**
     * Deletes a product by its primary key.
     *
     * @param productId unique product identifier
     * @return {@code true} if a row was deleted
     * @throws SQLException if deletion fails (for example due to foreign-key references)
     */
    boolean deleteProduct(int productId) throws SQLException;
}
