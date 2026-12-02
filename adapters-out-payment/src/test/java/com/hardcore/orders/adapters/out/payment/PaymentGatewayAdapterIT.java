package com.hardcore.orders.adapters.out.payment;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hardcore.orders.application.port.out.PaymentGateway;
import com.hardcore.orders.application.port.out.PaymentGateway.PaymentInstruction;
import com.hardcore.orders.application.service.PaymentGatewayUnavailableException;
import com.hardcore.orders.domain.payment.PaymentResult;
import com.hardcore.orders.domain.payment.PaymentResult.Approved;
import com.hardcore.orders.domain.payment.PaymentResult.Declined;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Verifies the payment adapter's resilience against a stubbed gateway (WireMock): the error
 * classifier, retry on transient 5xx, no retry on permanent 4xx, and the circuit breaker opening.
 */
@SpringBootTest
class PaymentGatewayAdapterIT {

    private static final WireMockServer WIREMOCK = new WireMockServer(options().dynamicPort());

    static {
        WIREMOCK.start();
    }

    @DynamicPropertySource
    static void gatewayUrl(DynamicPropertyRegistry registry) {
        registry.add("order-service.payment-gateway.base-url", WIREMOCK::baseUrl);
    }

    @Autowired private PaymentGateway gateway;
    @Autowired private CircuitBreakerRegistry circuitBreakerRegistry;

    private static final PaymentInstruction INSTRUCTION =
            new PaymentInstruction("order-1", new BigDecimal("25.50"), "USD");

    @BeforeEach
    void reset() {
        WIREMOCK.resetAll();
        circuitBreakerRegistry.circuitBreaker("paymentGateway").reset();
    }

    @Test
    void approved_response_maps_to_Approved() {
        WIREMOCK.stubFor(
                post(urlEqualTo("/authorize"))
                        .willReturn(okJson("{\"status\":\"APPROVED\",\"transactionId\":\"tx-123\"}")));

        PaymentResult result = gateway.authorize(INSTRUCTION);

        assertThat(result).isInstanceOf(Approved.class);
        assertThat(((Approved) result).transactionId().value()).isEqualTo("tx-123");
    }

    @Test
    void declined_response_maps_to_Declined_without_retry() {
        WIREMOCK.stubFor(
                post(urlEqualTo("/authorize"))
                        .willReturn(okJson("{\"status\":\"DECLINED\",\"reason\":\"card declined\"}")));

        PaymentResult result = gateway.authorize(INSTRUCTION);

        assertThat(result).isInstanceOf(Declined.class);
        assertThat(((Declined) result).reason()).isEqualTo("card declined");
        WIREMOCK.verify(1, com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor(urlEqualTo("/authorize")));
    }

    @Test
    void a_transient_5xx_is_retried_then_succeeds() {
        WIREMOCK.stubFor(
                post(urlEqualTo("/authorize"))
                        .inScenario("flaky")
                        .whenScenarioStateIs(com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED)
                        .willReturn(aResponse().withStatus(503))
                        .willSetStateTo("recovered"));
        WIREMOCK.stubFor(
                post(urlEqualTo("/authorize"))
                        .inScenario("flaky")
                        .whenScenarioStateIs("recovered")
                        .willReturn(okJson("{\"status\":\"APPROVED\",\"transactionId\":\"tx-9\"}")));

        PaymentResult result = gateway.authorize(INSTRUCTION);

        assertThat(result).isInstanceOf(Approved.class);
        WIREMOCK.verify(2, com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor(urlEqualTo("/authorize")));
    }

    @Test
    void a_permanent_4xx_is_not_retried() {
        WIREMOCK.stubFor(post(urlEqualTo("/authorize")).willReturn(aResponse().withStatus(400)));

        PaymentResult result = gateway.authorize(INSTRUCTION);

        assertThat(result).isInstanceOf(Declined.class);
        WIREMOCK.verify(1, com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor(urlEqualTo("/authorize")));
    }

    @Test
    void the_circuit_breaker_opens_and_stops_calling_the_gateway() {
        WIREMOCK.stubFor(post(urlEqualTo("/authorize")).willReturn(aResponse().withStatus(503)));

        // Drive failing calls until the breaker opens and the dependency is reported unavailable.
        PaymentGatewayUnavailableException opened = null;
        for (int i = 0; i < 10 && opened == null; i++) {
            try {
                gateway.authorize(INSTRUCTION); // returns RetryableFailure while the breaker is closed
            } catch (PaymentGatewayUnavailableException e) {
                opened = e;
            }
        }
        assertThat(opened).as("breaker should open").isNotNull();

        // Once open, calls short-circuit: no HTTP request reaches the gateway.
        int callsBefore = WIREMOCK.getAllServeEvents().size();
        assertThatThrownBy(() -> gateway.authorize(INSTRUCTION))
                .isInstanceOf(PaymentGatewayUnavailableException.class);
        assertThat(WIREMOCK.getAllServeEvents()).hasSize(callsBefore); // short-circuited
    }
}
