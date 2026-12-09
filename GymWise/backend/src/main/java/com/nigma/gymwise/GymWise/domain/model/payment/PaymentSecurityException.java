package com.nigma.gymwise.GymWise.domain.model.payment;

public class PaymentSecurityException extends RuntimeException {
    public PaymentSecurityException(String message) {
        super(message);
    }

    public PaymentSecurityException(String message, Throwable cause) {
        super(message, cause);
    }
}
