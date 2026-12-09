package com.nigma.gymwise.GymWise.domain.model.payment;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain event published when a payment transaction reaches APPROVED status.
 * Allows other bounded contexts (Memberships, Invoicing, Notifications) to react
 * without coupling the payment module to them.
 */
public record PaymentApprovedEvent(
        Long transactionId,
        UUID publicId,
        String reference,
        Integer userId,
        Integer paymentId,
        Integer membershipId,
        PaymentGateway gateway,
        PaymentMethod paymentMethod,
        Long amountInCents,
        String currency,
        Instant approvedAt
) {
}
