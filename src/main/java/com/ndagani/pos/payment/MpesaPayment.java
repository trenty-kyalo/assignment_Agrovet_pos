package com.ndagani.pos.payment;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * M-Pesa payment implementation that validates a 10-character alphanumeric transaction code.
 */
public class MpesaPayment extends Payment {

    private static final Pattern MPESA_CODE_PATTERN = Pattern.compile("^[A-Z0-9]{10}$");

    private final String transactionCode;

    public MpesaPayment(String transactionCode) {
        if (transactionCode == null) {
            throw new IllegalArgumentException("M-Pesa transaction code is required.");
        }
        String normalized = transactionCode.trim().toUpperCase();
        if (!MPESA_CODE_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Invalid M-Pesa code. Enter exactly 10 alphanumeric characters (e.g. SHK7X9M2Q1)."
            );
        }
        this.transactionCode = normalized;
    }

    @Override
    public Receipt process(double amount) {
        validatePositiveAmount(amount);
        double due = roundMoney(amount);

        return new Receipt(
                generateReceiptNumber(),
                LocalDateTime.now(),
                getPaymentMethod(),
                transactionCode,
                due,
                due,
                0.0
        );
    }

    @Override
    public String getPaymentMethod() {
        return "MPESA";
    }

    @Override
    public String getReferenceCode() {
        return transactionCode;
    }
}
