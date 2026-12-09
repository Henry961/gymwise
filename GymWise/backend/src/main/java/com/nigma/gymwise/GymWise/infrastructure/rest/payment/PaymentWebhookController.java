package com.nigma.gymwise.GymWise.infrastructure.rest.payment;

import com.nigma.gymwise.GymWise.application.payment.PaymentOrchestrationService;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentSecurityException;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentTransactionNotFoundException;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.WebhookProcessingResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Public HTTP endpoint receiving asynchronous webhook events from payment gateways (Wompi, PayPal).
 *
 * <p>Security & Architectural considerations:
 * <ul>
 *   <li>Consumes unparsed {@code String rawPayload} to guarantee byte-exact HMAC-SHA256 signature calculation.</li>
 *   <li>Excluded from JWT authentication filters in {@code SecurityConfig}.</li>
 *   <li>Protects against duplicate deliveries via database idempotency barrier.</li>
 * </ul>
 */
@Slf4j
@Tag(name = "Payment Webhooks", description = "Endpoints for external payment gateways asynchronous notifications")
@RestController
@RequestMapping("/api/v1/payments/webhooks")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class PaymentWebhookController {

    private final PaymentOrchestrationService orchestrationService;

    @Operation(summary = "Receive and process gateway webhook event")
    @PostMapping(value = "/{gateway}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WebhookProcessingResult> handleWebhook(
            @PathVariable("gateway") String gatewayStr,
            @RequestBody String rawPayload,
            @RequestHeader HttpHeaders headers,
            HttpServletRequest request) {

        log.info("Received incoming webhook for gateway: [{}]", gatewayStr);

        PaymentGateway gateway;
        try {
            gateway = PaymentGateway.valueOf(gatewayStr.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            log.warn("Unknown gateway in webhook URL: {}", gatewayStr);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(WebhookProcessingResult.failed(null, "Unsupported payment gateway: " + gatewayStr));
        }

        // Extract client IP
        String clientIp = resolveClientIp(request);

        // Convert HttpHeaders to standard Map<String, String>
        Map<String, String> headerMap = new HashMap<>();
        headers.forEach((key, values) -> {
            if (values != null && !values.isEmpty()) {
                headerMap.put(key, values.get(0));
            }
        });

        try {
            WebhookProcessingResult result = orchestrationService.processWebhook(gateway, rawPayload, headerMap, clientIp);
            return ResponseEntity.ok(result);
        } catch (PaymentSecurityException e) {
            log.warn("Security check failed for webhook [{}] from IP [{}]: {}", gateway, clientIp, e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(WebhookProcessingResult.failed(gateway, "Signature verification failed: " + e.getMessage()));
        } catch (PaymentTransactionNotFoundException e) {
            log.warn("Transaction reference not found during webhook processing: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(WebhookProcessingResult.failed(gateway, e.getMessage()));
        } catch (Exception e) {
            log.error("Unhandled error processing webhook for gateway [{}]: {}", gateway, e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(WebhookProcessingResult.failed(gateway, "Internal processing error: " + e.getMessage()));
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isBlank()) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
