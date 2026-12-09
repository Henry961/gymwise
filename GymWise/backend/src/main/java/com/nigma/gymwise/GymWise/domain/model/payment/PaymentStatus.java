package com.nigma.gymwise.GymWise.domain.model.payment;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle of a payment transaction, modelled as an explicit state machine.
 *
 * <pre>
 *   PENDING ──► PROCESSING ──► APPROVED ──► REFUNDED
 *      │            │
 *      ├────────────┴──► DECLINED | VOIDED | ERROR | EXPIRED
 *      │
 *   EXPIRED ──► APPROVED | DECLINED   (late gateway confirmation)
 * </pre>
 */
public enum PaymentStatus {

    PENDING,
    PROCESSING,
    APPROVED,
    DECLINED,
    VOIDED,
    ERROR,
    EXPIRED,
    REFUNDED;

    private Set<PaymentStatus> allowedNext;

    static {
        PENDING.allowedNext    = EnumSet.of(PROCESSING, APPROVED, DECLINED, VOIDED, ERROR, EXPIRED);
        PROCESSING.allowedNext = EnumSet.of(APPROVED, DECLINED, VOIDED, ERROR, EXPIRED);
        APPROVED.allowedNext   = EnumSet.of(REFUNDED);
        EXPIRED.allowedNext    = EnumSet.of(APPROVED, DECLINED);
        DECLINED.allowedNext   = EnumSet.noneOf(PaymentStatus.class);
        VOIDED.allowedNext     = EnumSet.noneOf(PaymentStatus.class);
        ERROR.allowedNext      = EnumSet.noneOf(PaymentStatus.class);
        REFUNDED.allowedNext   = EnumSet.noneOf(PaymentStatus.class);
    }

    public boolean canTransitionTo(PaymentStatus target) {
        return target != null && allowedNext != null && allowedNext.contains(target);
    }

    public Set<PaymentStatus> allowedTransitions() {
        return allowedNext == null ? Collections.emptySet() : Collections.unmodifiableSet(allowedNext);
    }

    public boolean isOpen() {
        return this == PENDING || this == PROCESSING;
    }

    public boolean isFinal() {
        return !isOpen();
    }
}
