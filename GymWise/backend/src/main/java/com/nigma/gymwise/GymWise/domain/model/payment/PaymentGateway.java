package com.nigma.gymwise.GymWise.domain.model.payment;

import java.util.EnumSet;
import java.util.Set;

/**
 * Supported payment gateways. Used as the Strategy key by the gateway factory.
 */
public enum PaymentGateway {

    WOMPI(EnumSet.of(PaymentMethod.PSE, PaymentMethod.CARD, PaymentMethod.NEQUI,
            PaymentMethod.BANCOLOMBIA_TRANSFER)),

    PAYPAL(EnumSet.of(PaymentMethod.PAYPAL_WALLET, PaymentMethod.CARD));

    private final Set<PaymentMethod> supportedMethods;

    PaymentGateway(Set<PaymentMethod> supportedMethods) {
        this.supportedMethods = supportedMethods;
    }

    public boolean supports(PaymentMethod method) {
        return supportedMethods.contains(method);
    }
}
