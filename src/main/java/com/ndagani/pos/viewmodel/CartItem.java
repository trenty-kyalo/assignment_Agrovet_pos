package com.ndagani.pos.viewmodel;

import com.ndagani.pos.model.Product;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Observable line item displayed in the POS Cart {@code TableView}.
 */
public class CartItem {

    private final Product product;
    private final StringProperty productName;
    private final ObjectProperty<BigDecimal> unitPrice;
    private final IntegerProperty quantity;
    private final ObjectProperty<BigDecimal> lineTotal;

    public CartItem(Product product, int quantity) {
        this.product = Objects.requireNonNull(product, "product must not be null");
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }
        this.productName = new SimpleStringProperty(product.getProductName());
        this.unitPrice = new SimpleObjectProperty<>(product.getPrice().setScale(2, RoundingMode.HALF_UP));
        this.quantity = new SimpleIntegerProperty(quantity);
        this.lineTotal = new SimpleObjectProperty<>(computeLineTotal(product.getPrice(), quantity));
    }

    public Product getProduct() {
        return product;
    }

    public int getProductId() {
        return product.getProductId();
    }

    public String getProductName() {
        return productName.get();
    }

    public StringProperty productNameProperty() {
        return productName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice.get();
    }

    public ObjectProperty<BigDecimal> unitPriceProperty() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity.get();
    }

    public void setQuantity(int newQuantity) {
        if (newQuantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero.");
        }
        this.quantity.set(newQuantity);
        this.lineTotal.set(computeLineTotal(getUnitPrice(), newQuantity));
    }

    public IntegerProperty quantityProperty() {
        return quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal.get();
    }

    public ObjectProperty<BigDecimal> lineTotalProperty() {
        return lineTotal;
    }

    private BigDecimal computeLineTotal(BigDecimal price, int qty) {
        return price.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
    }
}
