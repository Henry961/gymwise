package com.nigma.gymwise.GymWise.infrastructure.dto.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentMethod;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Builder;

import java.util.Collections;
import java.util.Map;

/**
 * Command received from client / frontend or internal services to initiate a payment flow.
 */
@Builder(toBuilder = true)
public record PaymentOrderCommand(
        @NotNull(message = "User ID is required")
        Integer userId,

        Integer paymentId,

        Integer membershipId,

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
        @Email(message = "Invalid customer email")
        String customerEmail,

        String customerName,

        String customerPhone,

        String customerDocument,

        String customerDocumentType,

        String customerIp,

        String idempotencyKey,

        String redirectUrl,

        Map<String, Object> metadata,

        Map<String, Object> gatewaySpecificData
) {
    public PaymentOrderCommand {
        metadata = metadata == null ? Collections.emptyMap() : Map.copyOf(metadata);
        gatewaySpecificData = gatewaySpecificData == null ? Collections.emptyMap() : Map.copyOf(gatewaySpecificData);
    }
}
