package com.hardcore.orders;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.hardcore.orders.application.messaging.EventChannels;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end payment behaviour (Week 5 deliverable) against the gateway stub: an approved payment
 * drives the order to PAID; a gateway that keeps failing drives the message through the delay tiers
 * and, once attempts are exhausted, to the DLQ with the attempt counter at its max.
 *
 * <p>Test overrides keep the circuit breaker closed (so transient failures burn attempts rather than
 * being treated as a down dependency) and shrink the tier TTLs so the retry cycle is fast.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class PaymentProcessingIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    @ServiceConnection
    static RabbitMQContainer rabbit = new RabbitMQContainer("rabbitmq:3.13-management-alpine");

    private static final WireMockServer WIREMOCK = new WireMockServer(options().dynamicPort());

    static {
        WIREMOCK.start();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("order-service.payment-gateway.base-url", WIREMOCK::baseUrl);
        registry.add("order-service.payment-retry.delays-ms", () -> "400,400,400");
        registry.add("resilience4j.retry.instances.paymentGateway.max-attempts", () -> "1");
        registry.add(
                "resilience4j.circuitbreaker.instances.paymentGateway.minimum-number-of-calls",
                () -> "1000");
    }

    @Autowired private TestRestTemplate rest;
    @Autowired private RabbitTemplate rabbitTemplate;

    private static final String BODY =
            """
            { "lines": [ { "sku": "SKU-1", "quantity": 1,
                           "unitPrice": { "amount": 10.00, "currency": "USD" } } ] }
            """;

    private String placeOrder(String key) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", key);
        return rest.postForEntity("/orders", new HttpEntity<>(BODY, headers), String.class)
                .getHeaders()
                .getLocation()
                .getPath();
    }

    @Test
    void approved_payment_reaches_paid() {
        WIREMOCK.stubFor(
                post(urlEqualTo("/authorize"))
                        .willReturn(okJson("{\"status\":\"APPROVED\",\"transactionId\":\"tx-ok\"}")));

        String order = placeOrder("pay-ok");

        await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> rest.getForObject(order, String.class).contains("\"status\":\"PAID\""));
    }

    @Test
    void a_failing_gateway_sends_the_message_through_the_tiers_to_the_dlq() {
        WIREMOCK.stubFor(post(urlEqualTo("/authorize")).willReturn(aResponse().withStatus(503)));

        placeOrder("pay-poison");

        AtomicReference<Message> dead = new AtomicReference<>();
        await()
                .atMost(Duration.ofSeconds(40))
                .until(
                        () -> {
                            Message m = rabbitTemplate.receive(EventChannels.PAYMENT_REQUESTED_DLQ);
                            if (m != null) {
                                dead.set(m);
                                return true;
                            }
                            return false;
                        });

        // It was retried through all three tiers before being dead-lettered, not sent straight to the DLQ.
        assertThat((Integer) dead.get().getMessageProperties().getHeader("x-attempt")).isEqualTo(3);
    }
}
