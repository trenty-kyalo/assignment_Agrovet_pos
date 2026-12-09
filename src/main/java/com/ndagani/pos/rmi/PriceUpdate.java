package com.ndagani.pos.rmi;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Immutable, {@link Serializable} data transfer object representing a product price update
 * published by the Ndagani Agrovet head office over Java RMI.
 */
public final class PriceUpdate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final int productId;
    private final String productName;
    private final BigDecimal newPrice;
    private final LocalDate effectiveDate;

    public PriceUpdate(int productId, String productName, BigDecimal newPrice, LocalDate effectiveDate) {
        if (productId <= 0) {
            throw new IllegalArgumentException("productId must be positive.");
        }
        this.productId = productId;
        this.productName = Objects.requireNonNull(productName, "productName must not be null");
        this.newPrice = Objects.requireNonNull(newPrice, "newPrice must not be null");
        this.effectiveDate = Objects.requireNonNull(effectiveDate, "effectiveDate must not be null");
    }

    public int getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public BigDecimal getNewPrice() {
        return newPrice;
    }

    public LocalDate getEffectiveDate() {
        return effectiveDate;
    }

    @Override
    public String toString() {
        return "PriceUpdate{"
                + "productId=" + productId
                + ", productName='" + productName + '\''
                + ", newPrice=" + newPrice
                + ", effectiveDate=" + effectiveDate
                + '}';
    }
}
