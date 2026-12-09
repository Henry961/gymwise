package com.nigma.gymwise.GymWise.infrastructure.dto.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;

public record WebhookProcessingResult(
        boolean success,
        boolean ignoredAsDuplicate,
        PaymentGateway gateway,
        String eventId,
        String reference,
        PaymentStatus previousStatus,
        PaymentStatus currentStatus,
        String message
) {
    public static WebhookProcessingResult duplicate(PaymentGateway gateway, String eventId, String message) {
        return new WebhookProcessingResult(true, true, gateway, eventId, null, null, null, message);
    }

    public static WebhookProcessingResult processed(PaymentGateway gateway,
                                                   String eventId,
                                                   String reference,
                                                   PaymentStatus previousStatus,
                                                   PaymentStatus currentStatus,
                                                   String message) {
        return new WebhookProcessingResult(true, false, gateway, eventId, reference, previousStatus, currentStatus, message);
    }

    public static WebhookProcessingResult failed(PaymentGateway gateway, String message) {
        return new WebhookProcessingResult(false, false, gateway, null, null, null, null, message);
    }
}
