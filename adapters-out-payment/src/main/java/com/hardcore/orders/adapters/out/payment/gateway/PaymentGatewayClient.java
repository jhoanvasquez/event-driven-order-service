package com.hardcore.orders.adapters.out.payment.gateway;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * HTTP client for the external payment gateway, wrapped by Resilience4j. The error classifier lives
 * here: 5xx and I/O/timeout become {@link TransientGatewayException} (retried); other 4xx become
 * {@link PermanentGatewayException} (not retried). A 200 response carries the business outcome
 * ({@code APPROVED} / {@code DECLINED}), which is not a failure.
 *
 * <p>Decorator order is Resilience4j's default — {@code Retry(CircuitBreaker(...))} — so each retry
 * attempt is counted by the breaker, and an open circuit raises {@code CallNotPermittedException}
 * which the retry ignores (configured), so it is not retried in-process.
 */
@Component
public class PaymentGatewayClient {

    private final RestClient restClient;

    public PaymentGatewayClient(RestClient paymentGatewayRestClient) {
        this.restClient = paymentGatewayRestClient;
    }

    @Retry(name = "paymentGateway")
    @CircuitBreaker(name = "paymentGateway")
    public GatewayResponse authorize(GatewayRequest request) {
        try {
            return restClient
                    .post()
                    .uri("/authorize")
                    .body(request)
                    .retrieve()
                    .onStatus(
                            HttpStatusCode::is5xxServerError,
                            (req, res) -> {
                                throw new TransientGatewayException("gateway 5xx: " + res.getStatusCode());
                            })
                    .onStatus(
                            HttpStatusCode::is4xxClientError,
                            (req, res) -> {
                                throw new PermanentGatewayException("gateway 4xx: " + res.getStatusCode());
                            })
                    .body(GatewayResponse.class);
        } catch (ResourceAccessException e) {
            // connect/read timeout or connection reset
            throw new TransientGatewayException("gateway I/O: " + e.getMessage());
        }
    }
}
