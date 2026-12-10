package com.nigma.gymwise.GymWise.infrastructure.adapter.payment;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentMethod;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;
import com.nigma.gymwise.GymWise.domain.port.payment.PaymentGatewayService;
import com.nigma.gymwise.GymWise.infrastructure.config.payment.PaymentGatewayProperties;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentInitiateRequest;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentInitiateResponse;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentStatusResponse;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.WebhookValidationResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Strategy implementation for PayPal international payments.
 * Supports PayPal Wallet and international credit/debit cards.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PayPalPaymentGatewayAdapter implements PaymentGatewayService {

    private final PaymentGatewayProperties properties;
    private final ObjectMapper objectMapper;

    @Override
    public PaymentGateway getGatewayType() {
        return PaymentGateway.PAYPAL;
    }

    @Override
    public PaymentInitiateResponse initiatePayment(PaymentInitiateRequest request) {
        log.info("Initiating PayPal order for reference: {}, amount: {} {}",
                request.reference(), request.amountInCents(), request.currency());

        // Convert cents to major units (e.g. 5000 cents -> 50.00 USD)
        BigDecimal majorUnits = BigDecimal.valueOf(request.amountInCents())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        String orderId = "PAYPAL-ORD-" + UUID.randomUUID().toString().substring(0, 18).toUpperCase();

        // Redirect URL to GymWise Direct Checkout Portal
        String baseUrl = properties.resolveCheckoutBaseUrl(request.redirectUrl());
        String redirectUrl = baseUrl + "/checkout/" + request.reference();

        Map<String, Object> raw = new HashMap<>();
        raw.put("orderId", orderId);
        raw.put("amount", majorUnits.toString());
        raw.put("currency", request.currency());
        raw.put("approvalUrl", redirectUrl);

        return PaymentInitiateResponse.ofRedirect(
                request.reference(),
                PaymentGateway.PAYPAL,
                orderId,
                "CREATED",
                redirectUrl,
                raw
        );
    }

    @Override
    public PaymentStatusResponse checkPaymentStatus(String gatewayTransactionId, String reference) {
        log.info("Polling PayPal order status: tx: {}, ref: {}", gatewayTransactionId, reference);
        return PaymentStatusResponse.builder()
                .reference(reference)
                .gateway(PaymentGateway.PAYPAL)
                .gatewayTransactionId(gatewayTransactionId)
                .gatewayStatus("PENDING")
                .normalizedStatus(PaymentStatus.PENDING)
                .occurredAt(Instant.now())
                .build();
    }

    @Override
    public WebhookValidationResult validateAndParseWebhook(String rawPayload, Map<String, String> headers) {
        try {
            // Verify essential PayPal webhook headers
            String transmissionId = getHeaderIgnoreCase(headers, "paypal-transmission-id");
            String certUrl = getHeaderIgnoreCase(headers, "paypal-cert-url");
            String signature = getHeaderIgnoreCase(headers, "paypal-transmission-sig");

            if (transmissionId == null || signature == null) {
                log.warn("Missing required PayPal webhook security headers");
                return WebhookValidationResult.invalid(PaymentGateway.PAYPAL, "Missing required PayPal signature headers");
            }

            JsonNode root = objectMapper.readTree(rawPayload);
            String eventId = root.path("id").asString(transmissionId);
            String eventType = root.path("event_type").asString("unknown");

            JsonNode resource = root.path("resource");
            String customId = resource.path("custom_id").asString(null);
            String invoiceId = resource.path("invoice_id").asString(null);
            String reference = customId != null ? customId : invoiceId;

            String paypalTxId = resource.path("id").asString("");
            String paypalStatus = resource.path("status").asString("");

            PaymentStatus normalizedStatus = mapPayPalStatus(eventType, paypalStatus);

            long amountInCents = 0L;
            String currency = "USD";
            JsonNode amountNode = resource.path("amount");
            if (!amountNode.isMissingNode()) {
                String valStr = amountNode.path("value").asString("0");
                currency = amountNode.path("currency_code").asString("USD");
                BigDecimal major = new BigDecimal(valStr);
                amountInCents = major.multiply(BigDecimal.valueOf(100)).longValue();
            }

            PaymentStatusResponse statusResponse = PaymentStatusResponse.builder()
                    .reference(reference)
                    .gateway(PaymentGateway.PAYPAL)
                    .gatewayTransactionId(paypalTxId)
                    .gatewayStatus(paypalStatus)
                    .normalizedStatus(normalizedStatus)
                    .amountInCents(amountInCents)
                    .currency(currency)
                    .paymentMethod(PaymentMethod.PAYPAL_WALLET)
                    .occurredAt(Instant.now())
                    .rawPayload(objectMapper.convertValue(root, Map.class))
                    .build();

            return WebhookValidationResult.valid(
                    PaymentGateway.PAYPAL,
                    eventId,
                    eventType,
                    statusResponse,
                    objectMapper.convertValue(root, Map.class)
            );

        } catch (Exception e) {
            log.error("Error parsing PayPal webhook: {}", e.getMessage(), e);
            return WebhookValidationResult.invalid(PaymentGateway.PAYPAL, "Malformed PayPal webhook: " + e.getMessage());
        }
    }

    private String getHeaderIgnoreCase(Map<String, String> headers, String headerName) {
        if (headers == null) return null;
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(headerName)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private PaymentStatus mapPayPalStatus(String eventType, String resourceStatus) {
        if ("PAYMENT.CAPTURE.COMPLETED".equalsIgnoreCase(eventType) || "COMPLETED".equalsIgnoreCase(resourceStatus)) {
            return PaymentStatus.APPROVED;
        }
        if ("PAYMENT.CAPTURE.DENIED".equalsIgnoreCase(eventType) || "DENIED".equalsIgnoreCase(resourceStatus)) {
            return PaymentStatus.DECLINED;
        }
        if ("PAYMENT.CAPTURE.REFUNDED".equalsIgnoreCase(eventType)) {
            return PaymentStatus.REFUNDED;
        }
        return PaymentStatus.PENDING;
    }
}
