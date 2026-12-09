package com.ndagani.pos.payment;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Immutable receipt produced after a {@link Payment} is processed.
 */
public final class Receipt {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final String receiptNumber;
    private final LocalDateTime timestamp;
    private final String paymentMethod;
    private final String transactionReference;
    private final double amountDue;
    private final double amountPaid;
    private final double change;

    public Receipt(String receiptNumber,
                   LocalDateTime timestamp,
                   String paymentMethod,
                   String transactionReference,
                   double amountDue,
                   double amountPaid,
                   double change) {
        this.receiptNumber = Objects.requireNonNull(receiptNumber, "receiptNumber must not be null");
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp must not be null");
        this.paymentMethod = Objects.requireNonNull(paymentMethod, "paymentMethod must not be null");
        this.transactionReference = transactionReference != null ? transactionReference : "N/A";
        this.amountDue = amountDue;
        this.amountPaid = amountPaid;
        this.change = change;
    }

    public String getReceiptNumber() {
        return receiptNumber;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public double getAmountDue() {
        return amountDue;
    }

    public double getAmountPaid() {
        return amountPaid;
    }

    public double getChange() {
        return change;
    }

    /**
     * Returns a formatted human-readable receipt summary.
     *
     * @return formatted receipt text
     */
    public String formatText() {
        return String.format(
                """
                NDAGANI AGROVET POS RECEIPT
                ---------------------------
                Receipt No : %s
                Date/Time  : %s
                Method     : %s
                Reference  : %s
                Amount Due : KES %,.2f
                Amount Paid: KES %,.2f
                Change     : KES %,.2f
                ---------------------------
                """,
                receiptNumber,
                timestamp.format(TIME_FORMATTER),
                paymentMethod,
                transactionReference,
                amountDue,
                amountPaid,
                change
        );
    }
}
