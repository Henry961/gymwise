package com.nigma.gymwise.GymWise.domain.model.payment;

public enum PaymentAuditEventType {
    ORDER_CREATED,
    GATEWAY_REQUEST_SENT,
    GATEWAY_RESPONSE_RECEIVED,
    WEBHOOK_RECEIVED,
    WEBHOOK_DUPLICATE_IGNORED,
    STATUS_POLLED,
    STATUS_CHANGED,
    TRANSITION_REJECTED,
    AMOUNT_MISMATCH,
    ERROR
}
