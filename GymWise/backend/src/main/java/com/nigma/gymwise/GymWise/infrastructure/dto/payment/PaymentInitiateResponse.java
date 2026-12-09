package com.nigma.gymwise.GymWise.infrastructure.dto.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;
import lombok.Builder;

import java.util.Collections;
import java.util.Map;

/**
 * Normalized response after attempting to register an order with a gateway.
 */
@Builder(toBuilder = true)
public record PaymentInitiateResponse(
        String reference,
        PaymentGateway gateway,
        String gatewayTransactionId,
        String gatewayStatus,
        PaymentStatus status,
        String redirectUrl,
        boolean requiresRedirect,
        Map<String, Object> rawResponse
) {
        public PaymentInitiateResponse {
                rawResponse = rawResponse == null ? Collections.emptyMap() : Map.copyOf(rawResponse);
        }

        public static PaymentInitiateResponse ofRedirect(String reference,
                                                         PaymentGateway gateway,
                                                         String gatewayTransactionId,
                                                         String gatewayStatus,
                                                         String redirectUrl,
                                                         Map<String, Object> raw) {
                return PaymentInitiateResponse.builder()
                        .reference(reference)
                        .gateway(gateway)
                        .gatewayTransactionId(gatewayTransactionId)
                        .gatewayStatus(gatewayStatus)
                        .status(PaymentStatus.PENDING)
                        .redirectUrl(redirectUrl)
                        .requiresRedirect(true)
                        .rawResponse(raw)
                        .build();
        }
}
