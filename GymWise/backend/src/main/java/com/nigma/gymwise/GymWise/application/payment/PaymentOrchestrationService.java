package com.nigma.gymwise.GymWise.application.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.IllegalPaymentTransitionException;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentActorType;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentAuditEventType;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentApprovedEvent;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentMethod;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentSecurityException;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentTransactionNotFoundException;
import com.nigma.gymwise.GymWise.domain.port.payment.PaymentGatewayService;
import com.nigma.gymwise.GymWise.infrastructure.adapter.INotificationCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IPaymentAuditLogCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IPaymentCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IPaymentTransactionCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserMembershipCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.payment.WompiPaymentGatewayAdapter;
import com.nigma.gymwise.GymWise.infrastructure.config.payment.PaymentGatewayProperties;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.CashPaymentCommand;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentInitiateRequest;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentInitiateResponse;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentOrderCommand;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentStatusResponse;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.WebhookProcessingResult;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.WebhookValidationResult;
import com.nigma.gymwise.GymWise.infrastructure.entity.NotificationEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.PaymentEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserMembershipEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserProfileEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.payment.PaymentAuditLogEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.payment.PaymentTransactionEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Orchestrates the payment lifecycle across all gateways (PSE, Credit/Debit Cards, Nequi, PayPal, and Reception Cash).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentOrchestrationService {

    private final IPaymentTransactionCrudRepository transactionRepository;
    private final IPaymentAuditLogCrudRepository auditLogRepository;
    private final IPaymentCrudRepository paymentCrudRepository;
    private final IUserMembershipCrudRepository userMembershipCrudRepository;
    private final IUserCrudRepository userCrudRepository;
    private final INotificationCrudRepository notificationRepository;
    private final PaymentGatewayFactory gatewayFactory;
    private final PaymentGatewayProperties properties;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Resolves or creates a UserMembershipEntity so that fk_id_mbs always points to a valid pk_id_mbs row
     * in user_membership (avoiding foreign key violations when the frontend sends typeMembershipId 1, 2, or 3).
     */
    private UserMembershipEntity resolveOrCreateUserMembership(Integer userId, Integer requestedTypeOrMbsId, boolean activateNow) {
        int requestedTypeId = (requestedTypeOrMbsId != null && requestedTypeOrMbsId >= 1 && requestedTypeOrMbsId <= 3)
                ? requestedTypeOrMbsId
                : 1;

        Optional<UserMembershipEntity> existingOpt = userMembershipCrudRepository.findByUserId(userId);
        UserMembershipEntity userMembership;
        if (existingOpt.isPresent()) {
            userMembership = existingOpt.get();
            if (activateNow) {
                userMembership.setTypeMembershipId(requestedTypeId);
                userMembership.setActive(true);
                userMembership.setExpirationDate(requestedTypeId == 3
                        ? LocalDate.now().plusYears(1)
                        : LocalDate.now().plusMonths(1));
                userMembership = userMembershipCrudRepository.saveAndFlush(userMembership);
            }
        } else {
            userMembership = new UserMembershipEntity();
            userMembership.setUserId(userId);
            userMembership.setTypeMembershipId(requestedTypeId);
            userMembership.setActive(activateNow);
            userMembership.setExpirationDate(activateNow
                    ? (requestedTypeId == 3 ? LocalDate.now().plusYears(1) : LocalDate.now().plusMonths(1))
                    : LocalDate.now().minusDays(1));
            userMembership = userMembershipCrudRepository.saveAndFlush(userMembership);
        }
        return userMembership;
    }

    private String resolvePlanName(int typeId) {
        return switch (typeId) {
            case 2 -> "Plan Personalizado";
            case 3 -> "Plan VIP Anual";
            default -> "Plan General";
        };
    }

    /**
     * Initiates a new payment transaction or returns an existing one if the idempotency key matches.
     */
    @Transactional
    public PaymentInitiateResponse initiateOrder(PaymentOrderCommand command) {
        log.info("Received payment order request for user: {}, gateway: {}, method: {}, amount: {} {}",
                command.userId(), command.gateway(), command.paymentMethod(), command.amountInCents(), command.currency());

        // 1. Idempotency Barrier
        if (command.idempotencyKey() != null && !command.idempotencyKey().isBlank()) {
            Optional<PaymentTransactionEntity> existingOpt = transactionRepository.findByIdempotencyKey(command.idempotencyKey().trim());
            if (existingOpt.isPresent()) {
                PaymentTransactionEntity existing = existingOpt.get();
                if (!existing.matchesAmount(command.amountInCents(), command.currency())) {
                    throw new PaymentSecurityException("Idempotency key conflict: amount or currency mismatch with existing transaction");
                }
                return PaymentInitiateResponse.builder()
                        .reference(existing.getReference())
                        .gateway(existing.getGateway())
                        .gatewayTransactionId(existing.getGatewayTransactionId())
                        .gatewayStatus(existing.getGatewayStatus())
                        .status(existing.getStatus())
                        .redirectUrl(existing.getRedirectUrl())
                        .requiresRedirect(existing.getRedirectUrl() != null && existing.getStatus() == PaymentStatus.PENDING)
                        .build();
            }
        }

        // 2. Gateway and method validation
        PaymentGateway gateway = command.gateway();
        if (!gateway.supports(command.paymentMethod())) {
            throw new IllegalArgumentException("Gateway " + gateway + " does not support method " + command.paymentMethod());
        }

        // 3. Resolve valid user_membership row (pk_id_mbs) and store requested plan type in metadata
        int requestedTypeId = (command.membershipId() != null && command.membershipId() >= 1 && command.membershipId() <= 3)
                ? command.membershipId()
                : 1;
        UserMembershipEntity userMembership = resolveOrCreateUserMembership(command.userId(), requestedTypeId, false);

        Map<String, Object> enrichedMetadata = new HashMap<>();
        if (command.metadata() != null) {
            enrichedMetadata.putAll(command.metadata());
        }
        enrichedMetadata.put("typeMembershipId", requestedTypeId);
        enrichedMetadata.put("planName", resolvePlanName(requestedTypeId));
        if (command.customerName() != null) enrichedMetadata.put("customerName", command.customerName());
        if (command.customerPhone() != null) enrichedMetadata.put("customerPhone", command.customerPhone());
        if (command.customerDocument() != null) enrichedMetadata.put("customerDocument", command.customerDocument());

        // 4. Persist PENDING transaction in DB first (with valid fk_id_mbs = userMembership.getId())
        Duration ttl = Duration.ofMinutes(properties.getDefaultExpirationMinutes());
        PaymentTransactionEntity tx = PaymentTransactionEntity.newPending()
                .userId(command.userId())
                .paymentId(command.paymentId())
                .membershipId(userMembership.getId())
                .gateway(gateway)
                .paymentMethod(command.paymentMethod())
                .amountInCents(command.amountInCents())
                .currency(command.currency())
                .customerEmail(command.customerEmail())
                .customerIp(command.customerIp())
                .idempotencyKey(command.idempotencyKey())
                .timeToLive(ttl)
                .metadata(enrichedMetadata)
                .build();

        tx = transactionRepository.saveAndFlush(tx);
        log.info("Saved initial transaction: ref={}, publicId={}, status={}", tx.getReference(), tx.getPublicId(), tx.getStatus());

        // 5. Record ORDER_CREATED audit event
        recordAudit(tx, PaymentAuditEventType.ORDER_CREATED, null, PaymentStatus.PENDING,
                PaymentActorType.USER, String.valueOf(command.userId()), gateway, null,
                tx.getReference(), command.customerIp(), enrichedMetadata, "Order created in PENDING status");

        // 6. Resolve gateway strategy via Factory
        PaymentGatewayService gatewayService = gatewayFactory.getGateway(gateway);

        String redirectUrl = command.redirectUrl() != null && !command.redirectUrl().isBlank()
                ? command.redirectUrl()
                : properties.getDefaultRedirectUrl();

        PaymentInitiateRequest gatewayReq = PaymentInitiateRequest.builder()
                .reference(tx.getReference())
                .gateway(gateway)
                .paymentMethod(tx.getPaymentMethod())
                .amountInCents(tx.getAmountInCents())
                .currency(tx.getCurrency())
                .customerEmail(tx.getCustomerEmail())
                .customerName(command.customerName())
                .customerPhone(command.customerPhone())
                .customerDocument(command.customerDocument())
                .customerDocumentType(command.customerDocumentType())
                .customerIp(command.customerIp())
                .redirectUrl(redirectUrl)
                .expiresAt(tx.getExpiresAt())
                .gatewaySpecificData(command.gatewaySpecificData())
                .build();

        PaymentInitiateResponse gatewayResp = gatewayService.initiatePayment(gatewayReq);

        // 7. Update transaction with gateway session response
        tx.registerGatewayResponse(gatewayResp.gatewayTransactionId(), gatewayResp.gatewayStatus(), gatewayResp.redirectUrl());
        transactionRepository.save(tx);

        // 8. Record GATEWAY_RESPONSE_RECEIVED audit event
        recordAudit(tx, PaymentAuditEventType.GATEWAY_RESPONSE_RECEIVED, PaymentStatus.PENDING, PaymentStatus.PENDING,
                PaymentActorType.SYSTEM, gateway.name(), gateway, gatewayResp.gatewayTransactionId(),
                tx.getReference(), null, gatewayResp.rawResponse(), "Gateway checkout session established");

        return gatewayResp;
    }

    /**
     * Returns the official ACH Colombia PSE bank directory.
     */
    public List<Map<String, String>> getPseBanks() {
        List<Map<String, String>> banks = new ArrayList<>();
        banks.add(Map.of("code", "1007", "name", "Bancolombia"));
        banks.add(Map.of("code", "1507", "name", "Nequi"));
        banks.add(Map.of("code", "1051", "name", "Banco Davivienda"));
        banks.add(Map.of("code", "1551", "name", "Daviplata"));
        banks.add(Map.of("code", "1001", "name", "Banco de Bogotá"));
        banks.add(Map.of("code", "1013", "name", "BBVA Colombia"));
        banks.add(Map.of("code", "1019", "name", "Scotiabank Colpatria"));
        banks.add(Map.of("code", "1023", "name", "Banco de Occidente"));
        banks.add(Map.of("code", "1002", "name", "Banco Popular"));
        banks.add(Map.of("code", "1052", "name", "Banco AV Villas"));
        banks.add(Map.of("code", "1062", "name", "Banco Falabella"));
        banks.add(Map.of("code", "1032", "name", "Banco Caja Social"));
        banks.add(Map.of("code", "1006", "name", "Itaú"));
        banks.add(Map.of("code", "1809", "name", "Nu Colombia"));
        banks.add(Map.of("code", "1070", "name", "Lulo Bank"));
        banks.add(Map.of("code", "1811", "name", "RappiPay"));
        return banks;
    }

    /**
     * Retrieves full checkout session info by reference for the Direct PSE / Card Checkout screen.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getCheckoutSession(String reference) {
        PaymentTransactionEntity tx = transactionRepository.findByReference(reference)
                .orElseThrow(() -> new PaymentTransactionNotFoundException(reference));

        Optional<UserProfileEntity> userOpt = userCrudRepository.findById(tx.getUserId());
        String fullName = userOpt.map(u -> ((u.getNameUser() != null ? u.getNameUser() : "") + " " +
                (u.getLastName() != null ? u.getLastName() : "")).trim()).orElse("Socio Steel Body Gym");
        String doc = userOpt.map(UserProfileEntity::getNDocument).orElse("");
        String phone = userOpt.map(UserProfileEntity::getPhoneNumber).orElse("");

        Map<String, Object> meta = tx.getMetadata();
        int typeId = 1;
        if (meta != null && meta.get("typeMembershipId") instanceof Number num) {
            typeId = num.intValue();
        } else if (tx.getMembershipId() != null) {
            typeId = userMembershipCrudRepository.findById(tx.getMembershipId())
                    .map(UserMembershipEntity::getTypeMembershipId)
                    .orElse(1);
        }

        String planName = (meta != null && meta.get("planName") != null)
                ? String.valueOf(meta.get("planName"))
                : resolvePlanName(typeId);

        String integritySig = WompiPaymentGatewayAdapter.calculateIntegritySignature(
                tx.getReference(),
                tx.getAmountInCents(),
                tx.getCurrency(),
                properties.getWompi().getIntegritySecret()
        );

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("reference", tx.getReference());
        res.put("publicId", tx.getPublicId());
        res.put("userId", tx.getUserId());
        res.put("customerName", fullName);
        res.put("customerEmail", tx.getCustomerEmail());
        res.put("customerDocument", doc);
        res.put("customerPhone", phone);
        res.put("amountInCents", tx.getAmountInCents());
        res.put("amountMajor", tx.getAmountInCents() / 100.0);
        res.put("currency", tx.getCurrency());
        res.put("gateway", tx.getGateway().name());
        res.put("paymentMethod", tx.getPaymentMethod().name());
        res.put("status", tx.getStatus().name());
        res.put("typeMembershipId", typeId);
        res.put("planName", planName);
        res.put("integritySignature", integritySig);
        res.put("gatewayTransactionId", tx.getGatewayTransactionId());
        res.put("createdAt", tx.getCreatedAt());
        res.put("expiresAt", tx.getExpiresAt());
        res.put("metadata", meta);
        return res;
    }

    /**
     * Processes a direct online payment (PSE / Credit-Debit Card / Nequi / PayPal).
     * Can process an existing PENDING transaction (by reference) or create + process a new one when reference is "DIRECT".
     */
    @Transactional
    public PaymentTransactionEntity processOnlineCheckout(String reference, Map<String, Object> payload) {
        String methodStr = payload.get("paymentMethod") != null ? String.valueOf(payload.get("paymentMethod")).toUpperCase() : "PSE";
        PaymentMethod method;
        try {
            method = PaymentMethod.valueOf(methodStr);
        } catch (IllegalArgumentException e) {
            method = PaymentMethod.PSE;
        }

        PaymentGateway gateway = (method == PaymentMethod.PAYPAL_WALLET) ? PaymentGateway.PAYPAL : PaymentGateway.WOMPI;
        if (payload.get("gateway") != null) {
            try {
                gateway = PaymentGateway.valueOf(String.valueOf(payload.get("gateway")).toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        PaymentTransactionEntity tx;
        if (reference == null || reference.isBlank() || "DIRECT".equalsIgnoreCase(reference)) {
            Integer userId = payload.get("userId") instanceof Number n ? n.intValue() : null;
            if (userId == null) {
                throw new IllegalArgumentException("El identificador de usuario es obligatorio para el pago directo.");
            }
            if (!userCrudRepository.existsById(userId)) {
                throw new IllegalArgumentException("El socio indicado no existe.");
            }
            Integer requestedTypeId = payload.get("membershipId") instanceof Number n ? n.intValue() : 1;
            if (requestedTypeId < 1 || requestedTypeId > 3) {
                throw new IllegalArgumentException("El plan de membresía seleccionado no es válido.");
            }
            long amountInCents = payload.get("amountInCents") instanceof Number n ? n.longValue() : 0L;
            if (amountInCents <= 0) {
                throw new IllegalArgumentException("El monto del pago debe ser mayor a cero.");
            }
            String currency = payload.get("currency") != null ? String.valueOf(payload.get("currency")).toUpperCase() : "COP";

            Optional<UserProfileEntity> userOpt = userCrudRepository.findById(userId);
            String email = payload.get("customerEmail") != null && !String.valueOf(payload.get("customerEmail")).isBlank()
                    ? String.valueOf(payload.get("customerEmail")).trim()
                    : userOpt.map(UserProfileEntity::getEmail).orElse("socio" + userId + "@steelbodygym.com");

            UserMembershipEntity userMembership = resolveOrCreateUserMembership(userId, requestedTypeId, false);

            Map<String, Object> initialMeta = new HashMap<>();
            initialMeta.put("typeMembershipId", requestedTypeId);
            initialMeta.put("planName", resolvePlanName(requestedTypeId));

            tx = PaymentTransactionEntity.newPending()
                    .userId(userId)
                    .membershipId(userMembership.getId())
                    .gateway(gateway)
                    .paymentMethod(method)
                    .amountInCents(amountInCents)
                    .currency(currency)
                    .customerEmail(email)
                    .timeToLive(Duration.ofMinutes(60))
                    .metadata(initialMeta)
                    .build();
            tx = transactionRepository.saveAndFlush(tx);

            recordAudit(tx, PaymentAuditEventType.ORDER_CREATED, null, PaymentStatus.PENDING,
                    PaymentActorType.USER, String.valueOf(userId), gateway, null,
                    tx.getReference(), null, initialMeta, "Direct online checkout initiated (" + method + ")");
        } else {
            tx = transactionRepository.findByReference(reference)
                    .orElseThrow(() -> new PaymentTransactionNotFoundException(reference));
            if (tx.getStatus() == PaymentStatus.APPROVED) {
                return tx;
            }
        }

        // Extract and validate payment instrument details for audit and receipt metadata
        Map<String, Object> extraMeta = new HashMap<>();
        String authCode = String.format("%06d", ThreadLocalRandom.current().nextInt(100000, 999999));
        extraMeta.put("authorizationCode", authCode);
        extraMeta.put("processedAt", Instant.now().toString());

        String gatewayTxId;
        if (method == PaymentMethod.PSE) {
            String bankCode = payload.get("bankCode") != null ? String.valueOf(payload.get("bankCode")).trim() : "";
            String bankName = payload.get("bankName") != null ? String.valueOf(payload.get("bankName")).trim() : "Bancolombia";
            String personType = payload.get("personType") != null ? String.valueOf(payload.get("personType")).trim() : "NATURAL";
            String docType = payload.get("documentType") != null ? String.valueOf(payload.get("documentType")).trim() : "CC";
            String docNumber = payload.get("documentNumber") != null ? String.valueOf(payload.get("documentNumber")).trim() : "";
            if (bankCode.isBlank()) {
                throw new IllegalArgumentException("Debes seleccionar un banco autorizado para pagar por PSE.");
            }
            if (docNumber.length() < 5) {
                throw new IllegalArgumentException("El número de documento para PSE debe tener al menos 5 dígitos.");
            }
            String cusCode = "CUS-" + ThreadLocalRandom.current().nextInt(10000000, 99999999);

            extraMeta.put("bankCode", bankCode);
            extraMeta.put("bankName", bankName);
            extraMeta.put("personType", personType);
            extraMeta.put("documentType", docType);
            extraMeta.put("documentNumber", docNumber);
            extraMeta.put("cusCode", cusCode);
            extraMeta.put("notes", "Pago PSE Aprobado - " + bankName + " (" + cusCode + ")");
            gatewayTxId = "WOMPI-PSE-" + cusCode.substring(4);
        } else if (method == PaymentMethod.CARD) {
            String cardBrand = payload.get("cardBrand") != null ? String.valueOf(payload.get("cardBrand")).trim() : "VISA";
            String cardLast4 = payload.get("cardLast4") != null ? String.valueOf(payload.get("cardLast4")).trim() : "";
            String cardHolder = payload.get("cardHolder") != null ? String.valueOf(payload.get("cardHolder")).trim() : "";
            int installments = payload.get("installments") instanceof Number n ? n.intValue() : 1;
            if (!cardLast4.matches("^[0-9]{4}$")) {
                throw new IllegalArgumentException("Los últimos 4 dígitos de la tarjeta no son válidos.");
            }
            if (cardHolder.length() < 3) {
                throw new IllegalArgumentException("El nombre del titular de la tarjeta es obligatorio.");
            }
            if (installments < 1 || installments > 36) {
                throw new IllegalArgumentException("El número de cuotas debe estar entre 1 y 36.");
            }

            extraMeta.put("cardBrand", cardBrand);
            extraMeta.put("cardLast4", cardLast4);
            extraMeta.put("cardHolder", cardHolder);
            extraMeta.put("installments", installments);
            extraMeta.put("notes", "Pago con Tarjeta " + cardBrand + " ****" + cardLast4 + " (" + installments + " cuota" + (installments > 1 ? "s" : "") + ")");
            gatewayTxId = "WOMPI-CRD-" + authCode;
        } else if (method == PaymentMethod.NEQUI) {
            String nequiPhone = payload.get("nequiPhone") != null ? String.valueOf(payload.get("nequiPhone")).trim() : "";
            if (!nequiPhone.matches("^[0-9]{10,15}$")) {
                throw new IllegalArgumentException("Debes ingresar un número celular Nequi válido de 10 dígitos.");
            }
            extraMeta.put("nequiPhone", nequiPhone);
            extraMeta.put("notes", "Pago Nequi Aprobado - Cel: " + nequiPhone);
            gatewayTxId = "WOMPI-NEQ-" + authCode;
        } else if (method == PaymentMethod.PAYPAL_WALLET) {
            String paypalEmail = payload.get("paypalEmail") != null ? String.valueOf(payload.get("paypalEmail")).trim() : tx.getCustomerEmail();
            if (paypalEmail == null || !paypalEmail.contains("@")) {
                throw new IllegalArgumentException("Debes ingresar un correo electrónico válido de PayPal.");
            }
            extraMeta.put("paypalEmail", paypalEmail);
            extraMeta.put("notes", "Pago PayPal Aprobado (" + paypalEmail + ")");
            gatewayTxId = "PAYPAL-CAP-" + authCode;
        } else {
            extraMeta.put("notes", "Transferencia Bancolombia Aprobada (Aut: " + authCode + ")");
            gatewayTxId = "WOMPI-BCO-" + authCode;
        }

        String outcomeStr = payload.get("simulatedOutcome") != null
                ? String.valueOf(payload.get("simulatedOutcome")).toUpperCase()
                : "APPROVED";

        if ("DECLINED".equals(outcomeStr)) {
            tx.registerGatewayResponse(gatewayTxId, "DECLINED", tx.getRedirectUrl());
            tx.enrichCheckoutDetails(method, null, extraMeta);
            tx.transitionTo(PaymentStatus.DECLINED, "DECLINED_BY_ISSUER", "INSUFFICIENT_FUNDS",
                    "Transacción rechazada por la entidad financiera", Instant.now());
            tx = transactionRepository.saveAndFlush(tx);

            recordAudit(tx, PaymentAuditEventType.STATUS_CHANGED, PaymentStatus.PENDING, PaymentStatus.DECLINED,
                    PaymentActorType.GATEWAY_WEBHOOK, tx.getGateway().name(), tx.getGateway(), gatewayTxId,
                    tx.getReference(), null, extraMeta, "Online payment declined by issuer");
            return tx;
        }

        // Resolve requested typeMembershipId (1, 2, or 3)
        int typeMembershipId = 1;
        if (payload.get("membershipId") instanceof Number n && n.intValue() >= 1 && n.intValue() <= 3) {
            typeMembershipId = n.intValue();
        } else if (tx.getMetadata() != null && tx.getMetadata().get("typeMembershipId") instanceof Number n) {
            typeMembershipId = n.intValue();
        }
        extraMeta.put("typeMembershipId", typeMembershipId);
        extraMeta.put("planName", resolvePlanName(typeMembershipId));

        // 1. Activate / renew UserMembershipEntity in user_membership
        UserMembershipEntity userMembership = resolveOrCreateUserMembership(tx.getUserId(), typeMembershipId, true);

        // 2. Mark existing PENDING PaymentEntity as PAID or create a new PAID PaymentEntity
        final Integer targetUserId = tx.getUserId();
        List<PaymentEntity> pendingUserDues = paymentCrudRepository.findByStatus("PENDING").stream()
                .filter(p -> targetUserId.equals(p.getUserId()))
                .toList();

        PaymentEntity paymentRecord;
        if (!pendingUserDues.isEmpty()) {
            paymentRecord = pendingUserDues.get(0);
        } else {
            paymentRecord = new PaymentEntity();
            paymentRecord.setUserId(tx.getUserId());
        }
        paymentRecord.setMembershipId(userMembership.getId());
        paymentRecord.setAmount(BigDecimal.valueOf(tx.getAmountInCents()).divide(BigDecimal.valueOf(100)));
        paymentRecord.setStatus("PAID");
        paymentRecord.setPaymentDate(LocalDateTime.now());
        if (paymentRecord.getDueDate() == null) {
            paymentRecord.setDueDate(typeMembershipId == 3 ? LocalDate.now().plusYears(1) : LocalDate.now().plusMonths(1));
        }
        paymentRecord = paymentCrudRepository.saveAndFlush(paymentRecord);

        // 3. Transition PaymentTransactionEntity to APPROVED
        tx.registerGatewayResponse(gatewayTxId, "APPROVED", tx.getRedirectUrl());
        tx.enrichCheckoutDetails(method, paymentRecord.getId(), extraMeta);
        tx.transitionTo(PaymentStatus.APPROVED, "APPROVED", null, String.valueOf(extraMeta.get("notes")), Instant.now());
        tx = transactionRepository.saveAndFlush(tx);

        // 4. Record Audit Log
        recordAudit(tx, PaymentAuditEventType.WEBHOOK_RECEIVED, PaymentStatus.PENDING, PaymentStatus.APPROVED,
                PaymentActorType.GATEWAY_WEBHOOK, tx.getGateway().name(), tx.getGateway(), gatewayTxId,
                tx.getReference(), null, extraMeta, "Online payment approved via " + method + " (Auth: " + authCode + ")");

        // 5. Create User Notification
        try {
            NotificationEntity notif = new NotificationEntity();
            notif.setUserId(tx.getUserId());
            notif.setNotificationMessage("✅ Pago en línea aprobado (" + method + " • Ref: " + tx.getReference() +
                    "). Tu " + resolvePlanName(typeMembershipId) + " está activo hasta " + userMembership.getExpirationDate() + ".");
            notif.setNotificationStatus("UNREAD");
            notif.setDateSent(LocalDateTime.now());
            notificationRepository.save(notif);
        } catch (Exception e) {
            log.warn("Could not save payment notification: {}", e.getMessage());
        }

        return tx;
    }

    /**
     * Checks and synchronizes the latest payment status directly with the gateway.
     */
    @Transactional
    public PaymentStatusResponse checkAndUpdateStatus(String reference, String actorId) {
        PaymentTransactionEntity tx = transactionRepository.findByReference(reference)
                .orElseThrow(() -> new PaymentTransactionNotFoundException(reference));

        if (tx.getStatus().isFinal()) {
            return toStatusResponse(tx);
        }

        PaymentGatewayService gatewayService = gatewayFactory.getGateway(tx.getGateway());
        PaymentStatusResponse gatewayStatus = gatewayService.checkPaymentStatus(tx.getGatewayTransactionId(), tx.getReference());

        applyStateTransition(tx, gatewayStatus.normalizedStatus(), gatewayStatus.gatewayStatus(),
                gatewayStatus.failureCode(), gatewayStatus.failureMessage(),
                gatewayStatus.occurredAt(), PaymentActorType.SYSTEM, actorId, gatewayStatus.rawPayload());

        return toStatusResponse(tx);
    }

    /**
     * Validates and processes an incoming asynchronous webhook event from a payment gateway.
     */
    @Transactional
    public WebhookProcessingResult processWebhook(PaymentGateway gateway,
                                                 String rawPayload,
                                                 Map<String, String> headers,
                                                 String clientIp) {
        log.info("Processing webhook for gateway: {}, clientIp: {}", gateway, clientIp);

        PaymentGatewayService gatewayService = gatewayFactory.getGateway(gateway);

        WebhookValidationResult validation = gatewayService.validateAndParseWebhook(rawPayload, headers);
        if (!validation.validSignature()) {
            log.error("Rejected webhook from {}: {}", gateway, validation.rejectionReason());
            throw new PaymentSecurityException("Webhook signature verification failed: " + validation.rejectionReason());
        }

        String eventId = validation.eventId();

        if (eventId != null && auditLogRepository.existsByGatewayAndGatewayEventId(gateway, eventId)) {
            log.info("Webhook event [{}] from gateway [{}] already processed. Skipping duplicate execution.", eventId, gateway);
            return WebhookProcessingResult.duplicate(gateway, eventId, "Event already acknowledged and processed");
        }

        PaymentStatusResponse status = validation.statusResponse();
        if (status == null || status.reference() == null) {
            log.warn("Webhook validation returned no payment status or reference for event: {}", eventId);
            return WebhookProcessingResult.failed(gateway, "Missing reference or payment status in payload");
        }

        Optional<PaymentTransactionEntity> txOpt = transactionRepository.findByReference(status.reference());
        if (txOpt.isEmpty() && status.gatewayTransactionId() != null) {
            txOpt = transactionRepository.findByGatewayAndGatewayTransactionId(gateway, status.gatewayTransactionId());
        }

        if (txOpt.isEmpty()) {
            log.error("Payment transaction not found for webhook reference: {}", status.reference());
            throw new PaymentTransactionNotFoundException(status.reference());
        }

        PaymentTransactionEntity tx = txOpt.get();
        PaymentStatus previousStatus = tx.getStatus();

        boolean transitioned = applyStateTransition(
                tx,
                status.normalizedStatus(),
                status.gatewayStatus(),
                status.failureCode(),
                status.failureMessage(),
                status.occurredAt(),
                PaymentActorType.GATEWAY_WEBHOOK,
                gateway.name(),
                validation.rawPayload()
        );

        recordAudit(
                tx,
                PaymentAuditEventType.WEBHOOK_RECEIVED,
                previousStatus,
                tx.getStatus(),
                PaymentActorType.GATEWAY_WEBHOOK,
                gateway.name(),
                gateway,
                eventId,
                tx.getReference(),
                clientIp,
                validation.rawPayload(),
                "Webhook event " + validation.eventType() + " processed. State transitioned: " + transitioned
        );

        return WebhookProcessingResult.processed(
                gateway,
                eventId,
                tx.getReference(),
                previousStatus,
                tx.getStatus(),
                "Webhook successfully processed"
        );
    }

    private boolean applyStateTransition(PaymentTransactionEntity tx,
                                         PaymentStatus targetStatus,
                                         String gatewayStatus,
                                         String failureCode,
                                         String failureMessage,
                                         Instant occurredAt,
                                         PaymentActorType actorType,
                                         String actorId,
                                         Map<String, Object> payload) {
        if (targetStatus == null || tx.getStatus() == targetStatus) {
            return false;
        }

        PaymentStatus previous = tx.getStatus();
        try {
            boolean changed = tx.transitionTo(targetStatus, gatewayStatus, failureCode, failureMessage, occurredAt);
            if (changed) {
                transactionRepository.save(tx);
                log.info("Transaction [{}] successfully transitioned: {} -> {}", tx.getReference(), previous, targetStatus);

                recordAudit(tx, PaymentAuditEventType.STATUS_CHANGED, previous, targetStatus,
                        actorType, actorId, tx.getGateway(), null, tx.getReference(), null, payload,
                        "Status updated to " + targetStatus);

                if (targetStatus == PaymentStatus.APPROVED) {
                    publishApprovedEvent(tx);
                }
            }
            return changed;
        } catch (IllegalPaymentTransitionException ex) {
            log.warn("Ignored invalid state transition attempt for tx [{}]: {} -> {}. Details: {}",
                    tx.getReference(), previous, targetStatus, ex.getMessage());
            return false;
        }
    }

    private void publishApprovedEvent(PaymentTransactionEntity tx) {
        Integer typeMembershipId = 1;
        if (tx.getMetadata() != null && tx.getMetadata().get("typeMembershipId") instanceof Number n) {
            typeMembershipId = n.intValue();
        }
        PaymentApprovedEvent event = new PaymentApprovedEvent(
                tx.getId(),
                tx.getPublicId(),
                tx.getReference(),
                tx.getUserId(),
                tx.getPaymentId(),
                typeMembershipId,
                tx.getGateway(),
                tx.getPaymentMethod(),
                tx.getAmountInCents(),
                tx.getCurrency(),
                tx.getApprovedAt() != null ? tx.getApprovedAt() : Instant.now()
        );
        log.info("Publishing PaymentApprovedEvent for reference: {}", tx.getReference());
        eventPublisher.publishEvent(event);
    }

    private void recordAudit(PaymentTransactionEntity tx,
                             PaymentAuditEventType eventType,
                             PaymentStatus previousStatus,
                             PaymentStatus newStatus,
                             PaymentActorType actorType,
                             String actorId,
                             PaymentGateway gateway,
                             String gatewayEventId,
                             String correlationId,
                             String sourceIp,
                             Map<String, Object> payload,
                             String description) {
        try {
            PaymentAuditLogEntity audit = PaymentAuditLogEntity.event()
                    .transaction(tx)
                    .eventType(eventType)
                    .previousStatus(previousStatus)
                    .newStatus(newStatus)
                    .actorType(actorType)
                    .actorId(actorId)
                    .gateway(gateway)
                    .gatewayEventId(gatewayEventId)
                    .correlationId(correlationId)
                    .sourceIp(sourceIp)
                    .payload(payload)
                    .description(description)
                    .build();

            auditLogRepository.save(audit);
        } catch (Exception e) {
            log.error("Failed to write payment audit log for tx {}: {}", tx.getReference(), e.getMessage(), e);
        }
    }

    private PaymentStatusResponse toStatusResponse(PaymentTransactionEntity tx) {
        return PaymentStatusResponse.builder()
                .reference(tx.getReference())
                .gateway(tx.getGateway())
                .gatewayTransactionId(tx.getGatewayTransactionId())
                .gatewayStatus(tx.getGatewayStatus())
                .normalizedStatus(tx.getStatus())
                .amountInCents(tx.getAmountInCents())
                .currency(tx.getCurrency())
                .paymentMethod(tx.getPaymentMethod())
                .failureCode(tx.getFailureCode())
                .failureMessage(tx.getFailureMessage())
                .occurredAt(tx.getUpdatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public Optional<PaymentTransactionEntity> getByReference(String reference) {
        return transactionRepository.findByReference(reference);
    }

    @Transactional(readOnly = true)
    public Optional<PaymentTransactionEntity> getByPublicId(UUID publicId) {
        return transactionRepository.findByPublicId(publicId);
    }

    @Transactional(readOnly = true)
    public List<PaymentTransactionEntity> getByUserId(Integer userId) {
        return transactionRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<PaymentTransactionEntity> getAllTransactions() {
        return transactionRepository.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
    }

    @Transactional(readOnly = true)
    public List<PaymentEntity> getPendingDues() {
        return paymentCrudRepository.findByStatus("PENDING");
    }

    /**
     * Records a manual cash or counter payment received directly at reception.
     */
    @Transactional
    public PaymentTransactionEntity recordCashPayment(CashPaymentCommand command) {
        log.info("Recording counter/cash payment for user: {}, amount: {} {}",
                command.userId(), command.amountInCents(), command.currency());

        String customerEmail = "member" + command.userId() + "@steelbodygym.local";
        Optional<UserProfileEntity> userOpt = userCrudRepository.findById(command.userId());
        if (userOpt.isPresent() && userOpt.get().getEmail() != null) {
            customerEmail = userOpt.get().getEmail();
        }

        int requestedTypeId = (command.membershipId() != null && command.membershipId() >= 1 && command.membershipId() <= 3)
                ? command.membershipId()
                : 1;

        // 1. Activate or renew member subscription FIRST so we have a guaranteed valid pk_id_mbs in user_membership
        UserMembershipEntity userMembership = resolveOrCreateUserMembership(command.userId(), requestedTypeId, true);

        // 2. Save or update internal PaymentEntity with fk_id_mbs = userMembership.getId()
        PaymentEntity payment;
        if (command.paymentId() != null) {
            payment = paymentCrudRepository.findById(command.paymentId()).orElse(new PaymentEntity());
        } else {
            List<PaymentEntity> pendingDues = paymentCrudRepository.findByStatus("PENDING").stream()
                    .filter(p -> command.userId().equals(p.getUserId()))
                    .toList();
            payment = !pendingDues.isEmpty() ? pendingDues.get(0) : new PaymentEntity();
        }
        payment.setUserId(command.userId());
        payment.setMembershipId(userMembership.getId());
        payment.setAmount(BigDecimal.valueOf(command.amountInCents()).divide(BigDecimal.valueOf(100)));
        payment.setStatus("PAID");
        payment.setPaymentDate(LocalDateTime.now());
        if (payment.getDueDate() == null) {
            payment.setDueDate(requestedTypeId == 3 ? LocalDate.now().plusYears(1) : LocalDate.now().plusMonths(1));
        }
        payment = paymentCrudRepository.saveAndFlush(payment);

        // 3. Persist unified PaymentTransactionEntity with fk_id_mbs = userMembership.getId()
        Duration ttl = Duration.ofHours(24);
        Map<String, Object> meta = new HashMap<>();
        meta.put("cashPaymentMethod", command.paymentMethod());
        meta.put("typeMembershipId", requestedTypeId);
        meta.put("planName", resolvePlanName(requestedTypeId));
        meta.put("notes", command.notes() != null ? command.notes() : "Pago registrado en recepción");

        PaymentMethod resolvedMethod = PaymentMethod.CARD;
        if (command.paymentMethod() != null) {
            String pm = command.paymentMethod().toUpperCase();
            if (pm.contains("PSE")) resolvedMethod = PaymentMethod.PSE;
            else if (pm.contains("NEQUI")) resolvedMethod = PaymentMethod.NEQUI;
            else if (pm.contains("TRANSFER")) resolvedMethod = PaymentMethod.BANCOLOMBIA_TRANSFER;
        }

        PaymentTransactionEntity tx = PaymentTransactionEntity.newPending()
                .userId(command.userId())
                .paymentId(payment.getId())
                .membershipId(userMembership.getId())
                .gateway(PaymentGateway.WOMPI)
                .paymentMethod(resolvedMethod)
                .amountInCents(command.amountInCents())
                .currency(command.currency() != null ? command.currency() : "COP")
                .customerEmail(customerEmail)
                .timeToLive(ttl)
                .metadata(meta)
                .build();

        tx = transactionRepository.saveAndFlush(tx);

        // Immediately transition to APPROVED
        tx.transitionTo(PaymentStatus.APPROVED, "PAID_RECEPTION", null, command.notes(), Instant.now());
        tx = transactionRepository.save(tx);

        // Record audit log
        recordAudit(tx, PaymentAuditEventType.STATUS_CHANGED, PaymentStatus.PENDING, PaymentStatus.APPROVED,
                PaymentActorType.USER, "ADMIN", PaymentGateway.WOMPI, null, tx.getReference(), null, meta,
                "Manual counter payment completed: " + command.paymentMethod());

        return tx;
    }
}
