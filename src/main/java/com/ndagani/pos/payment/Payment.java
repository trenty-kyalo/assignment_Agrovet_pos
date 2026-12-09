package com.ndagani.pos.payment;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

/**
 * Abstract base class for POS payment methods.
 * Checkout invokes {@link #process(double)} polymorphically through a {@code Payment} reference.
 */
public abstract class Payment {

    /**
     * Processes a payment for the specified sale amount and produces an immutable {@link Receipt}.
     *
     * @param amount total amount due in KES (must be positive)
     * @return immutable {@link Receipt} representing the processed payment
     */
    public abstract Receipt process(double amount);

    /**
     * Returns the database payment method identifier ({@code CASH} or {@code MPESA}).
     *
     * @return payment method name
     */
    public abstract String getPaymentMethod();

    /**
     * Returns an optional external reference code (such as an M-Pesa code), or {@code null} if none.
     *
     * @return transaction reference code or {@code null}
     */
    public String getReferenceCode() {
        return null;
    }

    protected void validatePositiveAmount(double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0.0) {
            throw new IllegalArgumentException("Payment amount must be greater than zero.");
        }
    }

    protected double roundMoney(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    protected String generateReceiptNumber() {
        return "RCP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
