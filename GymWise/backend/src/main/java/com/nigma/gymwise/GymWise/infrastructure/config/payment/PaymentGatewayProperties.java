package com.nigma.gymwise.GymWise.infrastructure.config.payment;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "gymwise.payment")
@Getter
@Setter
public class PaymentGatewayProperties {

    private int defaultExpirationMinutes = 60;
    private String frontendBaseUrl = "https://frontend-production-9468.up.railway.app";
    private String defaultRedirectUrl = "https://frontend-production-9468.up.railway.app/dashboard";

    public String resolveCheckoutBaseUrl(String candidateRedirectUrl) {
        if (candidateRedirectUrl != null && candidateRedirectUrl.startsWith("http") && !candidateRedirectUrl.contains("localhost")) {
            try {
                java.net.URI uri = java.net.URI.create(candidateRedirectUrl);
                return uri.getScheme() + "://" + uri.getAuthority();
            } catch (Exception ignored) {
            }
        }
        return frontendBaseUrl != null ? frontendBaseUrl.replaceAll("/+$", "") : "https://frontend-production-9468.up.railway.app";
    }

    private WompiProperties wompi = new WompiProperties();
    private PayPalProperties paypal = new PayPalProperties();

    @Getter
    @Setter
    public static class WompiProperties {
        private String publicKey = "pub_test_Q5yDA9xoKdePzhSGeVe9KvxXQKIO5Sm0";
        private String privateKey = "prv_test_example";
        private String integritySecret = "test_integrity_b9f0c2a8e3d1475896a241";
        private String eventsSecret = "test_events_7493821048593021";
        private String baseUrl = "https://sandbox.wompi.co/v1";
        private String checkoutUrl = "https://checkout.wompi.co/p/";
    }

    @Getter
    @Setter
    public static class PayPalProperties {
        private String clientId = "test_paypal_client_id";
        private String clientSecret = "test_paypal_client_secret";
        private String webhookId = "test_paypal_webhook_id";
        private String baseUrl = "https://api-m.sandbox.paypal.com";
        private String checkoutUrl = "https://www.sandbox.paypal.com/checkoutnow";
    }
}
