package com.ndagani.pos.payment;

import java.time.LocalDateTime;

/**
 * Cash payment implementation that validates cash tendered and calculates change due.
 */
public class CashPayment extends Payment {

    private final double cashTendered;

    public CashPayment(double cashTendered) {
        if (Double.isNaN(cashTendered) || Double.isInfinite(cashTendered) || cashTendered <= 0.0) {
            throw new IllegalArgumentException("Cash tendered must be greater than zero.");
        }
        this.cashTendered = roundMoney(cashTendered);
    }

    @Override
    public Receipt process(double amount) {
        validatePositiveAmount(amount);
        double due = roundMoney(amount);

        if (cashTendered < due) {
            throw new IllegalArgumentException(
                    String.format("Insufficient cash tendered. Due: KES %,.2f, Tendered: KES %,.2f", due, cashTendered)
            );
        }

        double change = roundMoney(cashTendered - due);
        return new Receipt(
                generateReceiptNumber(),
                LocalDateTime.now(),
                getPaymentMethod(),
                "CASH",
                due,
                cashTendered,
                change
        );
    }

    @Override
    public String getPaymentMethod() {
        return "CASH";
    }

    public double getCashTendered() {
        return cashTendered;
    }
}
