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

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Strategy implementation for Wompi Colombia (Bancolombia group).
 * Supports PSE, Credit/Debit cards, Nequi, and Bancolombia transfer.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WompiPaymentGatewayAdapter implements PaymentGatewayService {

    private final PaymentGatewayProperties properties;
    private final ObjectMapper objectMapper;

    @Override
    public PaymentGateway getGatewayType() {
        return PaymentGateway.WOMPI;
    }

    @Override
    public PaymentInitiateResponse initiatePayment(PaymentInitiateRequest request) {
        log.info("Initiating Wompi payment session for reference: {}, amount: {} {}",
                request.reference(), request.amountInCents(), request.currency());

        String integritySecret = properties.getWompi().getIntegritySecret();
        String signature = calculateIntegritySignature(request.reference(), request.amountInCents(), request.currency(), integritySecret);

        String publicKey = properties.getWompi().getPublicKey();

        // Build GymWise Direct PSE & Card Checkout URL
        String baseUrl = properties.resolveCheckoutBaseUrl(request.redirectUrl());
        String redirectUrl = baseUrl + "/checkout/" + urlEncode(request.reference());

        Map<String, Object> raw = new HashMap<>();
        raw.put("integritySignature", signature);
        raw.put("checkoutUrl", redirectUrl);
        raw.put("publicKey", publicKey);
        raw.put("preferredMethod", request.paymentMethod() != null ? request.paymentMethod().name() : "PSE");

        // Pre-assigned internal Wompi session token/reference
        String temporaryGatewayTxId = "WOMPI-INIT-" + UUID.randomUUID();

        return PaymentInitiateResponse.ofRedirect(
                request.reference(),
                PaymentGateway.WOMPI,
                temporaryGatewayTxId,
                "PENDING",
                redirectUrl,
                raw
        );
    }

    @Override
    public PaymentStatusResponse checkPaymentStatus(String gatewayTransactionId, String reference) {
        log.info("Polling Wompi status for tx: {}, ref: {}", gatewayTransactionId, reference);
        // Direct polling adapter (can connect to Wompi GET /v1/transactions/{id})
        return PaymentStatusResponse.builder()
                .reference(reference)
                .gateway(PaymentGateway.WOMPI)
                .gatewayTransactionId(gatewayTransactionId)
                .gatewayStatus("PENDING")
                .normalizedStatus(PaymentStatus.PENDING)
                .occurredAt(Instant.now())
                .build();
    }

    @Override
    public WebhookValidationResult validateAndParseWebhook(String rawPayload, Map<String, String> headers) {
        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            JsonNode eventNode = root.get("event");
            String event = eventNode != null ? eventNode.asString("") : "unknown";

            JsonNode dataNode = root.path("data").path("transaction");
            if (dataNode.isMissingNode()) {
                return WebhookValidationResult.invalid(PaymentGateway.WOMPI, "Missing transaction node in Wompi webhook");
            }

            JsonNode sigNode = root.path("signature");
            String receivedChecksum = sigNode.path("checksum").asString(null);
            JsonNode propertiesNode = sigNode.path("properties");
            long timestamp = root.path("timestamp").asLong(0);

            String eventsSecret = properties.getWompi().getEventsSecret();

            // Cryptographic validation of Wompi Checksum (mandatory)
            if (receivedChecksum == null || receivedChecksum.isBlank() || !propertiesNode.isArray() || propertiesNode.isEmpty()) {
                log.warn("Missing or empty signature node in Wompi webhook");
                return WebhookValidationResult.invalid(PaymentGateway.WOMPI, "Missing cryptographic signature or properties in webhook payload");
            }

            StringBuilder concat = new StringBuilder();
            for (JsonNode prop : propertiesNode) {
                String propName = prop.asString("");
                String val = resolveNestedProperty(root.path("data"), propName);
                concat.append(val);
            }
            concat.append(timestamp);
            concat.append(eventsSecret);

            String calculatedChecksum = sha256Hex(concat.toString());
            if (!calculatedChecksum.equalsIgnoreCase(receivedChecksum)) {
                log.warn("Wompi signature mismatch! Calculated: {}, Received: {}", calculatedChecksum, receivedChecksum);
                return WebhookValidationResult.invalid(PaymentGateway.WOMPI, "Cryptographic signature verification failed");
            }

            // Extract normalized payment data
            String gatewayTxId = dataNode.path("id").asString("");
            String reference = dataNode.path("reference").asString("");
            String gatewayStatus = dataNode.path("status").asString("");
            long amountInCents = dataNode.path("amount_in_cents").asLong(0);
            String currency = dataNode.path("currency").asString("COP");
            String paymentMethodType = dataNode.path("payment_method_type").asString("CARD");
            String statusMessage = dataNode.path("status_message").asString(null);

            PaymentStatus normalizedStatus = mapWompiStatus(gatewayStatus);
            PaymentMethod method = mapWompiPaymentMethod(paymentMethodType);

            PaymentStatusResponse statusResponse = PaymentStatusResponse.builder()
                    .reference(reference)
                    .gateway(PaymentGateway.WOMPI)
                    .gatewayTransactionId(gatewayTxId)
                    .gatewayStatus(gatewayStatus)
                    .normalizedStatus(normalizedStatus)
                    .amountInCents(amountInCents)
                    .currency(currency)
                    .paymentMethod(method)
                    .failureCode(normalizedStatus == PaymentStatus.DECLINED || normalizedStatus == PaymentStatus.ERROR ? gatewayStatus : null)
                    .failureMessage(statusMessage)
                    .occurredAt(Instant.now())
                    .rawPayload(objectMapper.convertValue(root, Map.class))
                    .build();

            String eventId = gatewayTxId + "-" + gatewayStatus + "-" + timestamp;

            return WebhookValidationResult.valid(
                    PaymentGateway.WOMPI,
                    eventId,
                    event,
                    statusResponse,
                    objectMapper.convertValue(root, Map.class)
            );

        } catch (Exception e) {
            log.error("Error parsing Wompi webhook: {}", e.getMessage(), e);
            return WebhookValidationResult.invalid(PaymentGateway.WOMPI, "Malformed JSON or parsing error: " + e.getMessage());
        }
    }

    private String resolveNestedProperty(JsonNode dataNode, String propPath) {
        String[] parts = propPath.split("\\.");
        JsonNode current = dataNode;
        for (String part : parts) {
            current = current.path(part);
        }
        return current.isMissingNode() || current.isNull() ? "" : current.asString("");
    }

    public static String calculateIntegritySignature(String reference, Long amountInCents, String currency, String integritySecret) {
        String raw = reference + amountInCents + currency + integritySecret;
        return sha256Hex(raw);
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    private static String urlEncode(String val) {
        return URLEncoder.encode(val, StandardCharsets.UTF_8);
    }

    private PaymentStatus mapWompiStatus(String wompiStatus) {
        if (wompiStatus == null) return PaymentStatus.PENDING;
        return switch (wompiStatus.toUpperCase()) {
            case "APPROVED" -> PaymentStatus.APPROVED;
            case "DECLINED" -> PaymentStatus.DECLINED;
            case "VOIDED" -> PaymentStatus.VOIDED;
            case "ERROR" -> PaymentStatus.ERROR;
            default -> PaymentStatus.PENDING;
        };
    }

    private PaymentMethod mapWompiPaymentMethod(String methodType) {
        if (methodType == null) return PaymentMethod.CARD;
        return switch (methodType.toUpperCase()) {
            case "PSE" -> PaymentMethod.PSE;
            case "NEQUI" -> PaymentMethod.NEQUI;
            case "BANCOLOMBIA_TRANSFER", "BANCOLOMBIA_COLLECT" -> PaymentMethod.BANCOLOMBIA_TRANSFER;
            default -> PaymentMethod.CARD;
        };
    }
}
