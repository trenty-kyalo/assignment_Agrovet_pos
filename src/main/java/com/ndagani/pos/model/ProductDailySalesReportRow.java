package com.ndagani.pos.model;

import java.math.BigDecimal;

/**
 * Read-only projection representing one product's sales totals for a calendar day.
 */
public class ProductDailySalesReportRow {

    private final int productId;
    private final String productName;
    private final int quantitySold;
    private final BigDecimal amountEarned;

    public ProductDailySalesReportRow(int productId,
                                      String productName,
                                      int quantitySold,
                                      BigDecimal amountEarned) {
        this.productId = productId;
        this.productName = productName;
        this.quantitySold = quantitySold;
        this.amountEarned = amountEarned;
    }

    public int getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantitySold() {
        return quantitySold;
    }

    public BigDecimal getAmountEarned() {
        return amountEarned;
    }
}
