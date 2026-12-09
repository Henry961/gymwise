package com.nigma.gymwise.GymWise.domain.port.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentMethod;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentInitiateRequest;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentInitiateResponse;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentStatusResponse;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.WebhookValidationResult;

import java.util.Map;

/**
 * Strategy port for external payment gateways (Wompi, PayPal, Stripe, etc.).
 *
 * <p>Principles:
 * <ul>
 *   <li><b>Single Responsibility:</b> Only handles external communication, signature validation,
 *       and data translation. It does NOT touch local persistence or orchestrate orders.</li>
 *   <li><b>Open/Closed:</b> Adding a new gateway requires ONLY a new implementation of this
 *       interface and registering it as a Spring Bean. The orchestration service never changes.</li>
 *   <li><b>Liskov Substitution:</b> Any gateway implementation can be substituted transparently
 *       by the orchestrator through the factory.</li>
 * </ul>
 */
public interface PaymentGatewayService {

    /**
     * Identifies the gateway strategy handled by this service (e.g. WOMPI, PAYPAL).
     * Used by the {@code PaymentGatewayFactory} to resolve the correct bean.
     */
    PaymentGateway getGatewayType();

    /**
     * Checks if this gateway implementation supports the specified payment method.
     */
    default boolean supports(PaymentMethod method) {
        return getGatewayType() != null && getGatewayType().supports(method);
    }

    /**
     * Registers an order / payment session with the external gateway and acquires
     * the redirection URL or authorization details for the customer.
     *
     * @param request normalized request parameters.
     * @return normalized response containing gateway transaction ID and redirect URL.
     */
    PaymentInitiateResponse initiatePayment(PaymentInitiateRequest request);

    /**
     * Queries the gateway API directly to verify the latest status of a transaction.
     * Used by cron reconcilers or when the user returns from an off-site redirect.
     *
     * @param gatewayTransactionId gateway internal ID (if available).
     * @param reference merchant unique reference.
     * @return normalized transaction status.
     */
    PaymentStatusResponse checkPaymentStatus(String gatewayTransactionId, String reference);

    /**
     * Cryptographically validates the incoming webhook request (HMAC-SHA256 signature,
     * timestamp, headers) and extracts the normalized payment status and event ID.
     *
     * @param rawPayload unparsed raw JSON/HTTP body (vital for byte-exact HMAC checks).
     * @param headers HTTP headers received with the webhook (e.g. x-event-checksum, paypal-auth-algo).
     * @return result indicating if the signature is valid, along with the parsed event details.
     */
    WebhookValidationResult validateAndParseWebhook(String rawPayload, Map<String, String> headers);
}
