package com.nigma.gymwise.GymWise.infrastructure.rest.payment;

import com.nigma.gymwise.GymWise.application.payment.PaymentOrchestrationService;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentInitiateResponse;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentOrderCommand;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentStatusResponse;
import com.nigma.gymwise.GymWise.infrastructure.entity.payment.PaymentTransactionEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Client-facing REST controller for initiating payment orders, direct PSE/Card checkout, and querying transaction history.
 */
@Slf4j
@Tag(name = "Payment Management", description = "Endpoints for initiating and tracking gym payments")
@RestController
@RequestMapping("/api/v1/payments")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentOrchestrationService orchestrationService;

    @Operation(summary = "Get official ACH Colombia PSE financial institutions list")
    @GetMapping("/banks")
    public ResponseEntity<List<Map<String, String>>> getPseBanks() {
        return ResponseEntity.ok(orchestrationService.getPseBanks());
    }

    @Operation(summary = "Get checkout session details by reference")
    @GetMapping("/checkout/{reference}")
    public ResponseEntity<Map<String, Object>> getCheckoutSession(
            @PathVariable("reference") String reference) {
        return ResponseEntity.ok(orchestrationService.getCheckoutSession(reference));
    }

    @Operation(summary = "Process direct online payment (PSE / Credit-Debit Card / Nequi / PayPal)")
    @PostMapping("/checkout/{reference}/process")
    public ResponseEntity<PaymentTransactionEntity> processOnlineCheckout(
            @PathVariable("reference") String reference,
            @RequestBody Map<String, Object> payload) {
        PaymentTransactionEntity tx = orchestrationService.processOnlineCheckout(reference, payload);
        return ResponseEntity.ok(tx);
    }

    @Operation(summary = "Initiate a new payment transaction with a gateway (Wompi PSE / Cards / PayPal)")
    @PostMapping("/initiate")
    public ResponseEntity<PaymentInitiateResponse> initiatePayment(
            @Valid @RequestBody PaymentOrderCommand command,
            HttpServletRequest request) {

        String clientIp = command.customerIp() != null && !command.customerIp().isBlank()
                ? command.customerIp()
                : resolveClientIp(request);

        PaymentOrderCommand enriched = command.toBuilder()
                .customerIp(clientIp)
                .build();

        PaymentInitiateResponse response = orchestrationService.initiateOrder(enriched);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @Operation(summary = "Query latest payment status and synchronize with the gateway")
    @GetMapping("/{reference}/status")
    public ResponseEntity<PaymentStatusResponse> getPaymentStatus(
            @PathVariable("reference") String reference,
            HttpServletRequest request) {

        String clientIp = resolveClientIp(request);
        PaymentStatusResponse status = orchestrationService.checkAndUpdateStatus(reference, clientIp);
        return ResponseEntity.ok(status);
    }

    @Operation(summary = "Get full transaction details by reference")
    @GetMapping("/{reference}")
    public ResponseEntity<PaymentTransactionEntity> getTransactionByReference(
            @PathVariable("reference") String reference) {

        return orchestrationService.getByReference(reference)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @Operation(summary = "List payment transactions for a specific user")
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<PaymentTransactionEntity>> getTransactionsByUser(
            @PathVariable("userId") Integer userId) {

        List<PaymentTransactionEntity> transactions = orchestrationService.getByUserId(userId);
        return ResponseEntity.ok(transactions);
    }

    @Operation(summary = "List all payment transactions across all gateways and cash")
    @GetMapping("/all")
    public ResponseEntity<List<PaymentTransactionEntity>> getAllTransactions() {
        return ResponseEntity.ok(orchestrationService.getAllTransactions());
    }

    @Operation(summary = "List all pending billing dues")
    @GetMapping("/dues")
    public ResponseEntity<List<com.nigma.gymwise.GymWise.infrastructure.entity.PaymentEntity>> getPendingDues() {
        return ResponseEntity.ok(orchestrationService.getPendingDues());
    }

    @Operation(summary = "Record a manual counter/cash payment and renew membership")
    @PostMapping("/cash")
    public ResponseEntity<PaymentTransactionEntity> recordCashPayment(
            @Valid @RequestBody com.nigma.gymwise.GymWise.infrastructure.dto.payment.CashPaymentCommand command) {

        PaymentTransactionEntity tx = orchestrationService.recordCashPayment(command);
        return new ResponseEntity<>(tx, HttpStatus.CREATED);
    }

    private String resolveClientIp(HttpServletRequest request) {
        String xf = request.getHeader("X-Forwarded-For");
        if (xf != null && !xf.isBlank()) {
            return xf.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
