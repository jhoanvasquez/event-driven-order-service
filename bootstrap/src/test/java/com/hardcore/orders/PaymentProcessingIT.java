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
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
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
 * drives the order to PAID; a gateway that keeps failing drives the message, after retries, to the
 * DLQ.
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
    static void gatewayUrl(DynamicPropertyRegistry registry) {
        registry.add("order-service.payment-gateway.base-url", WIREMOCK::baseUrl);
    }

    @Autowired private TestRestTemplate rest;
    @Autowired private RabbitAdmin rabbitAdmin;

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

    private long dlqDepth() {
        var info = rabbitAdmin.getQueueInfo(EventChannels.PAYMENT_REQUESTED_DLQ);
        return info == null ? 0 : info.getMessageCount();
    }

    @Test
    void approved_payment_drives_the_order_to_paid_and_failures_land_in_the_dlq() {
        // Happy path: the gateway approves → the order reaches PAID.
        WIREMOCK.stubFor(
                post(urlEqualTo("/authorize"))
                        .willReturn(okJson("{\"status\":\"APPROVED\",\"transactionId\":\"tx-ok\"}")));

        String paidOrder = placeOrder("pay-ok");
        await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> rest.getForObject(paidOrder, String.class).contains("\"status\":\"PAID\""));

        // Poison path: the gateway keeps failing → after retries the message is dead-lettered.
        WIREMOCK.resetAll();
        WIREMOCK.stubFor(post(urlEqualTo("/authorize")).willReturn(aResponse().withStatus(503)));

        placeOrder("pay-poison");
        await().atMost(Duration.ofSeconds(40)).until(() -> dlqDepth() >= 1);
    }
}
