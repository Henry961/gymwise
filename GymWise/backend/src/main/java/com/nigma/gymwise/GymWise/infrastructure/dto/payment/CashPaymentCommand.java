package com.nigma.gymwise.GymWise.infrastructure.dto.payment;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

/**
 * Command for recording physical counter payments (Cash, Physical Card, Direct Transfer).
 */
@Builder(toBuilder = true)
public record CashPaymentCommand(
        @NotNull(message = "User ID is required")
        Integer userId,

        Integer membershipId,

        Integer paymentId,

        @NotNull(message = "Amount is required")
        @Min(value = 1, message = "Amount must be strictly positive")
        Long amountInCents,

        String currency,

        String paymentMethod, // CASH, PHYSICAL_CARD, TRANSFER

        String notes
) {
    public CashPaymentCommand {
        currency = (currency == null || currency.isBlank()) ? "COP" : currency;
        paymentMethod = (paymentMethod == null || paymentMethod.isBlank()) ? "CASH" : paymentMethod;
    }
}
