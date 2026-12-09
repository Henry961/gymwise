package com.nigma.gymwise.GymWise.domain.model.payment;

/**
 * Raised when attempting an invalid transition on {@link PaymentStatus}.
 */
public class IllegalPaymentTransitionException extends RuntimeException {

    private final PaymentStatus from;
    private final PaymentStatus to;

    public IllegalPaymentTransitionException(PaymentStatus from, PaymentStatus to) {
        super("Illegal payment status transition: " + from + " -> " + to);
        this.from = from;
        this.to = to;
    }

    public PaymentStatus getFrom() {
        return from;
    }

    public PaymentStatus getTo() {
        return to;
    }
}
