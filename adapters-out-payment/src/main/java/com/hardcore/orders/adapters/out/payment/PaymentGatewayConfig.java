package com.hardcore.orders.adapters.out.payment;

import java.time.Duration;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Builds the {@link RestClient} for the payment gateway with explicit connect and read timeouts —
 * no default infinite waits. Timeouts are the first layer of resilience; retry and the circuit
 * breaker sit on top (see {@code PaymentGatewayClient}).
 */
@Configuration
class PaymentGatewayConfig {

    @Bean
    RestClient paymentGatewayRestClient(PaymentGatewayProperties properties) {
        ClientHttpRequestFactorySettings settings =
                ClientHttpRequestFactorySettings.DEFAULTS
                        .withConnectTimeout(properties.connectTimeout())
                        .withReadTimeout(properties.readTimeout());
        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(ClientHttpRequestFactories.get(settings))
                .build();
    }

    record PaymentGatewayProperties(String baseUrl, Duration connectTimeout, Duration readTimeout) {}

    @Bean
    PaymentGatewayProperties paymentGatewayProperties(
            @org.springframework.beans.factory.annotation.Value("${order-service.payment-gateway.base-url}")
                    String baseUrl,
            @org.springframework.beans.factory.annotation.Value(
                            "${order-service.payment-gateway.connect-timeout:2s}")
                    Duration connectTimeout,
            @org.springframework.beans.factory.annotation.Value(
                            "${order-service.payment-gateway.read-timeout:2s}")
                    Duration readTimeout) {
        return new PaymentGatewayProperties(baseUrl, connectTimeout, readTimeout);
    }
}
