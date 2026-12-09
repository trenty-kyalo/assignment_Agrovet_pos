package com.ndagani.pos.payment;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PaymentTest {

    @Test
    void cashPaymentShouldCalculateChangeThroughPolymorphicReference() {
        Payment payment = new CashPayment(5000.00);
        Receipt receipt = payment.process(4200.00);

        assertEquals("CASH", receipt.getPaymentMethod());
        assertEquals(4200.00, receipt.getAmountDue(), 0.001);
        assertEquals(5000.00, receipt.getAmountPaid(), 0.001);
        assertEquals(800.00, receipt.getChange(), 0.001);
    }

    @Test
    void cashPaymentShouldRejectInsufficientCash() {
        Payment payment = new CashPayment(1000.00);
        assertThrows(IllegalArgumentException.class, () -> payment.process(1500.00));
    }

    @Test
    void mpesaPaymentShouldNormalizeAndValidateTenCharCode() {
        Payment payment = new MpesaPayment(" shk7x9m2q1 ");
        Receipt receipt = payment.process(2800.00);

        assertEquals("MPESA", receipt.getPaymentMethod());
        assertEquals("SHK7X9M2Q1", receipt.getTransactionReference());
        assertEquals("SHK7X9M2Q1", payment.getReferenceCode());
        assertEquals(0.0, receipt.getChange(), 0.001);
    }

    @Test
    void mpesaPaymentShouldRejectInvalidCodes() {
        assertThrows(IllegalArgumentException.class, () -> new MpesaPayment("SHORT"));
        assertThrows(IllegalArgumentException.class, () -> new MpesaPayment("TOO_LONG_12"));
        assertThrows(IllegalArgumentException.class, () -> new MpesaPayment("SHK7X9-2Q1"));
        assertThrows(IllegalArgumentException.class, () -> new MpesaPayment(""));
    }
}
