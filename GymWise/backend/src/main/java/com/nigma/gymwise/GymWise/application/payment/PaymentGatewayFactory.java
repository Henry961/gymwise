package com.nigma.gymwise.GymWise.application.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.UnsupportedPaymentGatewayException;
import com.nigma.gymwise.GymWise.domain.port.payment.PaymentGatewayService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Factory that encapsulates gateway resolution based on the {@link PaymentGateway} enum.
 * Applies the Open/Closed Principle: new gateways register automatically via Spring DI.
 */
@Slf4j
@Component
public class PaymentGatewayFactory {

    private final Map<PaymentGateway, PaymentGatewayService> gateways = new EnumMap<>(PaymentGateway.class);

    public PaymentGatewayFactory(List<PaymentGatewayService> gatewayServices) {
        for (PaymentGatewayService service : gatewayServices) {
            PaymentGateway type = service.getGatewayType();
            if (type != null) {
                gateways.put(type, service);
                log.info("Registered payment gateway strategy: [{}] -> {}", type, service.getClass().getSimpleName());
            }
        }
    }

    /**
     * Resolves the gateway service strategy or throws an exception if unsupported.
     */
    public PaymentGatewayService getGateway(PaymentGateway gateway) {
        return Optional.ofNullable(gateways.get(gateway))
                .orElseThrow(() -> new UnsupportedPaymentGatewayException(gateway));
    }

    /**
     * Checks if a gateway strategy is registered and active in the container.
     */
    public boolean isSupported(PaymentGateway gateway) {
        return gateway != null && gateways.containsKey(gateway);
    }
}
