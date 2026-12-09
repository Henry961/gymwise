package com.nigma.gymwise.GymWise.infrastructure.dto.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import lombok.Builder;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;

/**
 * Result of validating the cryptographic signature (HMAC-SHA256) of an incoming webhook
 * and parsing its event content into normalized payment status data.
 */
@Builder(toBuilder = true)
public record WebhookValidationResult(
        boolean validSignature,
        PaymentGateway gateway,
        String eventId,
        String eventType,
        Instant timestamp,
        PaymentStatusResponse statusResponse,
        String rejectionReason,
        Map<String, Object> rawPayload
) {
        public WebhookValidationResult {
                rawPayload = rawPayload == null ? Collections.emptyMap() : Map.copyOf(rawPayload);
                timestamp = timestamp == null ? Instant.now() : timestamp;
        }

        public static WebhookValidationResult invalid(PaymentGateway gateway, String reason) {
                return WebhookValidationResult.builder()
                        .validSignature(false)
                        .gateway(gateway)
                        .rejectionReason(reason)
                        .build();
        }

        public static WebhookValidationResult valid(PaymentGateway gateway,
                                                    String eventId,
                                                    String eventType,
                                                    PaymentStatusResponse statusResponse,
                                                    Map<String, Object> raw) {
                return WebhookValidationResult.builder()
                        .validSignature(true)
                        .gateway(gateway)
                        .eventId(eventId)
                        .eventType(eventType)
                        .statusResponse(statusResponse)
                        .rawPayload(raw)
                        .build();
        }
}
