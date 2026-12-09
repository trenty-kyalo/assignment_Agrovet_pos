package com.ndagani.pos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Read-only projection representing a single sale entry in the daily sales report.
 */
public class DailySaleReportRow {

    private final int saleId;
    private final LocalDateTime saleTime;
    private final String cashierUsername;
    private final String paymentMethod;
    private final String mpesaCode;
    private final int itemCount;
    private final BigDecimal totalAmount;

    public DailySaleReportRow(int saleId,
                              LocalDateTime saleTime,
                              String cashierUsername,
                              String paymentMethod,
                              String mpesaCode,
                              int itemCount,
                              BigDecimal totalAmount) {
        this.saleId = saleId;
        this.saleTime = saleTime;
        this.cashierUsername = cashierUsername;
        this.paymentMethod = paymentMethod;
        this.mpesaCode = mpesaCode;
        this.itemCount = itemCount;
        this.totalAmount = totalAmount;
    }

    public int getSaleId() {
        return saleId;
    }

    public LocalDateTime getSaleTime() {
        return saleTime;
    }

    public String getCashierUsername() {
        return cashierUsername;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getMpesaCode() {
        return mpesaCode;
    }

    public int getItemCount() {
        return itemCount;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }
}
