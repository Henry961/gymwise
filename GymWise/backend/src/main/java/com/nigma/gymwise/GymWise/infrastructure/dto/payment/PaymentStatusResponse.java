package com.nigma.gymwise.GymWise.infrastructure.dto.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentMethod;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;
import lombok.Builder;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;

/**
 * Normalized status of a payment transaction returned by either:
 * <ul>
 *   <li>Direct polling against the gateway REST API</li>
 *   <li>Validated webhook payload parsing</li>
 * </ul>
 */
@Builder(toBuilder = true)
public record PaymentStatusResponse(
        String reference,
        PaymentGateway gateway,
        String gatewayTransactionId,
        String gatewayStatus,
        PaymentStatus normalizedStatus,
        Long amountInCents,
        String currency,
        PaymentMethod paymentMethod,
        String failureCode,
        String failureMessage,
        Instant occurredAt,
        Map<String, Object> rawPayload
) {
        public PaymentStatusResponse {
                rawPayload = rawPayload == null ? Collections.emptyMap() : Map.copyOf(rawPayload);
                occurredAt = occurredAt == null ? Instant.now() : occurredAt;
        }

        public boolean isApproved() {
                return normalizedStatus == PaymentStatus.APPROVED;
        }

        public boolean isFinal() {
                return normalizedStatus != null && normalizedStatus.isFinal();
        }
}
