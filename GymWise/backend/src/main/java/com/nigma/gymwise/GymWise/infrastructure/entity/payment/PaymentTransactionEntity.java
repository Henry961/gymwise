package com.nigma.gymwise.GymWise.infrastructure.entity.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.IllegalPaymentTransitionException;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentMethod;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * A single payment attempt against an external gateway.
 */
@Entity
@Table(name = "payment_transaction")
@DynamicUpdate
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@ToString(onlyExplicitlyIncluded = true)
public class PaymentTransactionEntity {

    private static final Pattern ISO_CURRENCY = Pattern.compile("^[A-Z]{3}$");
    private static final Duration MIN_TTL = Duration.ofMinutes(1);
    private static final DateTimeFormatter REF_DATE =
            DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pk_id_transaction")
    private Long id;

    @ToString.Include
    @Column(name = "public_id", nullable = false, updatable = false, unique = true)
    private UUID publicId;

    @ToString.Include
    @Column(name = "reference", nullable = false, updatable = false, unique = true, length = 64)
    private String reference;

    @Column(name = "idempotency_key", updatable = false, unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "fk_id_user", nullable = false, updatable = false)
    private Integer userId;

    @Column(name = "fk_id_payment")
    private Integer paymentId;

    @Column(name = "fk_id_mbs", updatable = false)
    private Integer membershipId;

    @ToString.Include
    @Enumerated(EnumType.STRING)
    @Column(name = "gateway", nullable = false, updatable = false, length = 20)
    private PaymentGateway gateway;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    @ToString.Include
    @Column(name = "amount_in_cents", nullable = false, updatable = false)
    private Long amountInCents;

    @ToString.Include
    @Column(name = "currency", nullable = false, updatable = false, length = 3)
    private String currency;

    @ToString.Include
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "gateway_transaction_id", length = 100)
    private String gatewayTransactionId;

    @Column(name = "gateway_status", length = 50)
    private String gatewayStatus;

    @Column(name = "redirect_url", length = 2048)
    private String redirectUrl;

    @Column(name = "failure_code", length = 100)
    private String failureCode;

    @Column(name = "failure_message", length = 500)
    private String failureMessage;

    @Column(name = "customer_email", nullable = false, updatable = false, length = 150)
    private String customerEmail;

    @Column(name = "customer_ip", updatable = false, length = 45)
    private String customerIp;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", nullable = false)
    private Map<String, Object> metadata = new HashMap<>();

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "finalized_at")
    private Instant finalizedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @ToString.Include
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Builder(builderMethodName = "newPending", buildMethodName = "build")
    private static PaymentTransactionEntity createPending(Integer userId,
                                                          Integer paymentId,
                                                          Integer membershipId,
                                                          PaymentGateway gateway,
                                                          PaymentMethod paymentMethod,
                                                          Long amountInCents,
                                                          String currency,
                                                          String customerEmail,
                                                          String customerIp,
                                                          String idempotencyKey,
                                                          Duration timeToLive,
                                                          Map<String, Object> metadata) {

        Objects.requireNonNull(userId, "userId is required");
        Objects.requireNonNull(gateway, "gateway is required");
        Objects.requireNonNull(paymentMethod, "paymentMethod is required");
        Objects.requireNonNull(amountInCents, "amountInCents is required");
        Objects.requireNonNull(timeToLive, "timeToLive is required");

        if (amountInCents <= 0) {
            throw new IllegalArgumentException("amountInCents must be positive");
        }
        if (currency == null || !ISO_CURRENCY.matcher(currency).matches()) {
            throw new IllegalArgumentException("currency must be an ISO-4217 code (e.g. COP, USD)");
        }
        if (!gateway.supports(paymentMethod)) {
            throw new IllegalArgumentException(gateway + " does not support " + paymentMethod);
        }
        if (customerEmail == null || customerEmail.isBlank()) {
            throw new IllegalArgumentException("customerEmail is required");
        }
        if (timeToLive.compareTo(MIN_TTL) < 0) {
            throw new IllegalArgumentException("timeToLive must be at least " + MIN_TTL);
        }

        Instant now = Instant.now();
        PaymentTransactionEntity tx = new PaymentTransactionEntity();
        tx.publicId = UUID.randomUUID();
        tx.reference = buildReference(now, tx.publicId);
        tx.idempotencyKey = (idempotencyKey == null || idempotencyKey.isBlank()) ? null : idempotencyKey.trim();
        tx.userId = userId;
        tx.paymentId = paymentId;
        tx.membershipId = membershipId;
        tx.gateway = gateway;
        tx.paymentMethod = paymentMethod;
        tx.amountInCents = amountInCents;
        tx.currency = currency;
        tx.customerEmail = customerEmail.trim().toLowerCase(Locale.ROOT);
        tx.customerIp = customerIp;
        tx.metadata = metadata == null ? new HashMap<>() : new HashMap<>(metadata);
        tx.status = PaymentStatus.PENDING;
        tx.expiresAt = now.plus(timeToLive);
        return tx;
    }

    private static String buildReference(Instant now, UUID publicId) {
        String random = publicId.toString().replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
        return "GW-" + REF_DATE.format(now) + "-" + random;
    }

    public void registerGatewayResponse(String gatewayTransactionId, String gatewayStatus, String redirectUrl) {
        if (gatewayTransactionId != null) {
            this.gatewayTransactionId = gatewayTransactionId;
        }
        this.gatewayStatus = gatewayStatus;
        this.redirectUrl = redirectUrl;
    }

    public void enrichCheckoutDetails(PaymentMethod method, Integer paymentId, Map<String, Object> extraMetadata) {
        if (method != null) {
            this.paymentMethod = method;
        }
        if (paymentId != null) {
            this.paymentId = paymentId;
        }
        if (extraMetadata != null && !extraMetadata.isEmpty()) {
            if (this.metadata == null) {
                this.metadata = new HashMap<>();
            }
            this.metadata.putAll(extraMetadata);
        }
    }

    public boolean transitionTo(PaymentStatus target,
                                String gatewayStatus,
                                String failureCode,
                                String failureMessage,
                                Instant occurredAt) {
        Objects.requireNonNull(target, "target status is required");
        Instant at = occurredAt != null ? occurredAt : Instant.now();

        if (this.status == target) {
            return false;
        }
        if (!this.status.canTransitionTo(target)) {
            throw new IllegalPaymentTransitionException(this.status, target);
        }

        this.status = target;
        if (gatewayStatus != null) {
            this.gatewayStatus = gatewayStatus;
        }
        this.failureCode = failureCode;
        this.failureMessage = truncate(failureMessage, 500);

        if (target == PaymentStatus.APPROVED) {
            this.approvedAt = at;
        }
        if (target.isFinal() && target != PaymentStatus.REFUNDED) {
            this.finalizedAt = at;
        }
        return true;
    }

    public boolean isExpired(Instant now) {
        return status.isOpen() && now.isAfter(expiresAt);
    }

    public boolean matchesAmount(long otherAmountInCents, String otherCurrency) {
        return amountInCents == otherAmountInCents && currency.equalsIgnoreCase(otherCurrency);
    }

    public Map<String, Object> getMetadata() {
        return Collections.unmodifiableMap(metadata);
    }

    private static String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PaymentTransactionEntity other)) return false;
        return publicId != null && publicId.equals(other.publicId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(publicId);
    }
}
