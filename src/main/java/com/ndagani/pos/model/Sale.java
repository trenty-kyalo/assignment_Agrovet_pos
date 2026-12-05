package com.ndagani.pos.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Sale {

    private int saleId;
    private int userId;
    private LocalDateTime saleTime;
    private String paymentMethod;
    private String mpesaCode;
    private BigDecimal totalAmount;

    public Sale(int saleId, int userId, LocalDateTime saleTime,
                String paymentMethod, String mpesaCode,
                BigDecimal totalAmount) {
        this.saleId = saleId;
        this.userId = userId;
        this.saleTime = saleTime;
        this.paymentMethod = paymentMethod;
        this.mpesaCode = mpesaCode;
        this.totalAmount = totalAmount;
    }

    public int getSaleId() {
        return saleId;
    }

    public int getUserId() {
        return userId;
    }

    public LocalDateTime getSaleTime() {
        return saleTime;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getMpesaCode() {
        return mpesaCode;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }
}
