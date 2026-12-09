package com.nigma.gymwise.GymWise.domain.model.payment;

public class UnsupportedPaymentGatewayException extends RuntimeException {
    public UnsupportedPaymentGatewayException(PaymentGateway gateway) {
        super("Unsupported or unregistered payment gateway strategy: " + gateway);
    }

    public UnsupportedPaymentGatewayException(String message) {
        super(message);
    }
}
