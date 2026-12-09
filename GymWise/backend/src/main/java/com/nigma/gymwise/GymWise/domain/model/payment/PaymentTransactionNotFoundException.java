package com.nigma.gymwise.GymWise.domain.model.payment;

public class PaymentTransactionNotFoundException extends RuntimeException {
    public PaymentTransactionNotFoundException(String reference) {
        super("Payment transaction not found for reference: " + reference);
    }
}
