package com.nigma.gymwise.GymWise.infrastructure.dto.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentMethod;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;

/**
 * Normalized input request to initiate a payment attempt across any gateway.
 * Keeps gateway-specific details in {@link #gatewaySpecificData} (e.g. PSE bank code).
 */
@Builder(toBuilder = true)
public record PaymentInitiateRequest(
        @NotBlank(message = "Reference is required")
        String reference,

        @NotNull(message = "Gateway is required")
        PaymentGateway gateway,

        @NotNull(message = "Payment method is required")
        PaymentMethod paymentMethod,

        @NotNull(message = "Amount is required")
        @Min(value = 1, message = "Amount must be strictly positive")
        Long amountInCents,

        @NotBlank(message = "Currency is required")
        @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be an ISO-4217 3-letter code")
        String currency,

        @NotBlank(message = "Customer email is required")
        @Email(message = "Invalid email format")
        String customerEmail,

        String customerName,

        String customerPhone,

        String customerDocument,

        String customerDocumentType,

        String customerIp,

        @NotBlank(message = "Redirect URL is required")
        String redirectUrl,

        @NotNull(message = "Expiration time is required")
        Instant expiresAt,

        Map<String, Object> gatewaySpecificData
) {
        public PaymentInitiateRequest {
                gatewaySpecificData = gatewaySpecificData == null ? Collections.emptyMap() : Map.copyOf(gatewaySpecificData);
        }
}
