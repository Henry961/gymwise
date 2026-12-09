package com.nigma.gymwise.GymWise.infrastructure.entity.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentActorType;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentAuditEventType;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Append-only record of everything that happens to a payment transaction.
 */
@Entity
@Immutable
@Table(name = "payment_audit_log")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@ToString(onlyExplicitlyIncluded = true)
public class PaymentAuditLogEntity {

    private static final int DESCRIPTION_MAX = 500;

    @ToString.Include
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "pk_id_audit")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fk_id_transaction", nullable = false, updatable = false)
    private PaymentTransactionEntity transaction;

    @ToString.Include
    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, updatable = false, length = 40)
    private PaymentAuditEventType eventType;

    @ToString.Include
    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", updatable = false, length = 20)
    private PaymentStatus previousStatus;

    @ToString.Include
    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", updatable = false, length = 20)
    private PaymentStatus newStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false, updatable = false, length = 20)
    private PaymentActorType actorType;

    @Column(name = "actor_id", updatable = false, length = 150)
    private String actorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "gateway", updatable = false, length = 20)
    private PaymentGateway gateway;

    @ToString.Include
    @Column(name = "gateway_event_id", updatable = false, length = 150)
    private String gatewayEventId;

    @ToString.Include
    @Column(name = "correlation_id", updatable = false, length = 64)
    private String correlationId;

    @Column(name = "source_ip", updatable = false, length = 45)
    private String sourceIp;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "payload", updatable = false)
    private Map<String, Object> payload;

    @Column(name = "description", updatable = false, length = DESCRIPTION_MAX)
    private String description;

    @ToString.Include
    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Builder(builderMethodName = "event", buildMethodName = "build")
    private static PaymentAuditLogEntity create(PaymentTransactionEntity transaction,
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

        Objects.requireNonNull(transaction, "transaction is required");
        Objects.requireNonNull(eventType, "eventType is required");
        Objects.requireNonNull(actorType, "actorType is required");
        if (gatewayEventId != null && gateway == null) {
            throw new IllegalArgumentException("gatewayEventId requires gateway");
        }

        PaymentAuditLogEntity log = new PaymentAuditLogEntity();
        log.transaction = transaction;
        log.eventType = eventType;
        log.previousStatus = previousStatus;
        log.newStatus = newStatus;
        log.actorType = actorType;
        log.actorId = actorId;
        log.gateway = gateway;
        log.gatewayEventId = gatewayEventId;
        log.correlationId = correlationId;
        log.sourceIp = sourceIp;
        log.payload = payload == null ? null : new HashMap<>(payload);
        log.description = description == null || description.length() <= DESCRIPTION_MAX
                ? description
                : description.substring(0, DESCRIPTION_MAX);
        return log;
    }

    public Map<String, Object> getPayload() {
        return payload == null ? null : Collections.unmodifiableMap(payload);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PaymentAuditLogEntity other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
