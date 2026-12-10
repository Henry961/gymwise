package com.nigma.gymwise.GymWise;

import tools.jackson.databind.json.JsonMapper;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;
import com.nigma.gymwise.GymWise.infrastructure.adapter.payment.WompiPaymentGatewayAdapter;
import com.nigma.gymwise.GymWise.infrastructure.config.payment.PaymentGatewayProperties;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.WebhookValidationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WompiPaymentGatewayAdapterTest {

    private WompiPaymentGatewayAdapter adapter;
    private PaymentGatewayProperties properties;

    @BeforeEach
    void setUp() {
        properties = new PaymentGatewayProperties();
        properties.getWompi().setEventsSecret("test_events_secret_2026");
        properties.getWompi().setIntegritySecret("test_integrity_secret_2026");
        adapter = new WompiPaymentGatewayAdapter(properties, JsonMapper.builder().findAndAddModules().build());
    }

    @Test
    @DisplayName("Debe rechazar webhook de Wompi cuando el nodo signature o checksum está ausente")
    void shouldRejectWebhookWithoutSignatureNode() {
        String payloadWithoutSignature = """
                {
                  "event": "transaction.updated",
                  "data": {
                    "transaction": {
                      "id": "12345-wompi",
                      "reference": "GW-2026-ABCD",
                      "status": "APPROVED",
                      "amount_in_cents": 15000000,
                      "currency": "COP"
                    }
                  },
                  "timestamp": 1730000000
                }
                """;

        WebhookValidationResult result = adapter.validateAndParseWebhook(payloadWithoutSignature, Map.of());

        assertFalse(result.validSignature());
        assertNotNull(result.rejectionReason());
        assertTrue(result.rejectionReason().contains("Missing cryptographic signature"));
    }

    @Test
    @DisplayName("Debe rechazar webhook de Wompi cuando el checksum SHA-256 es inválido o alterado")
    void shouldRejectWebhookWithForgedChecksum() {
        String forgedPayload = """
                {
                  "event": "transaction.updated",
                  "data": {
                    "transaction": {
                      "id": "12345-wompi",
                      "reference": "GW-2026-ABCD",
                      "status": "APPROVED",
                      "amount_in_cents": 15000000,
                      "currency": "COP"
                    }
                  },
                  "signature": {
                    "properties": ["transaction.id", "transaction.status", "transaction.amount_in_cents"],
                    "checksum": "0000000000000000000000000000000000000000000000000000000000000000"
                  },
                  "timestamp": 1730000000
                }
                """;

        WebhookValidationResult result = adapter.validateAndParseWebhook(forgedPayload, Map.of());

        assertFalse(result.validSignature());
        assertEquals("Cryptographic signature verification failed", result.rejectionReason());
    }

    @Test
    @DisplayName("Debe aceptar y normalizar webhook de Wompi cuando la firma SHA-256 es auténtica")
    void shouldAcceptWebhookWithValidCryptographicChecksum() throws Exception {
        String txId = "12345-wompi";
        String status = "APPROVED";
        long amount = 15000000L;
        long timestamp = 1730000000L;
        String rawConcat = txId + status + amount + timestamp + "test_events_secret_2026";
        String validChecksum = sha256Hex(rawConcat);

        String validPayload = String.format("""
                {
                  "event": "transaction.updated",
                  "data": {
                    "transaction": {
                      "id": "%s",
                      "reference": "GW-2026-ABCD",
                      "status": "%s",
                      "amount_in_cents": %d,
                      "currency": "COP",
                      "payment_method_type": "PSE"
                    }
                  },
                  "signature": {
                    "properties": ["transaction.id", "transaction.status", "transaction.amount_in_cents"],
                    "checksum": "%s"
                  },
                  "timestamp": %d
                }
                """, txId, status, amount, validChecksum, timestamp);

        WebhookValidationResult result = adapter.validateAndParseWebhook(validPayload, Map.of());

        assertTrue(result.validSignature());
        assertNotNull(result.statusResponse());
        assertEquals("GW-2026-ABCD", result.statusResponse().reference());
        assertEquals(PaymentStatus.APPROVED, result.statusResponse().normalizedStatus());
        assertEquals(amount, result.statusResponse().amountInCents());
    }

    private static String sha256Hex(String input) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
        StringBuilder hexString = new StringBuilder();
        for (byte b : hash) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) hexString.append('0');
            hexString.append(hex);
        }
        return hexString.toString();
    }
}

