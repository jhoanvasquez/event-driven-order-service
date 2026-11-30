package com.hardcore.orders;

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
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end event flow (Week 4 deliverable, extended for Week 5): an order placed over REST flows
 * through the transactional outbox and the relay to RabbitMQ, where the payment consumer processes
 * it (gateway approves) and records it via the inbox. A duplicate delivery of the same event is
 * ignored.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class OrderEventFlowIT {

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
    @Autowired private JdbcTemplate jdbc;
    @Autowired private RabbitTemplate rabbitTemplate;

    private static final String BODY =
            """
            { "lines": [ { "sku": "SKU-1", "quantity": 1,
                           "unitPrice": { "amount": 10.00, "currency": "USD" } } ] }
            """;

    private int inboxCount() {
        return jdbc.queryForObject("select count(*) from inbox_events", Integer.class);
    }

    private HttpEntity<String> request(String idempotencyKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", idempotencyKey);
        return new HttpEntity<>(BODY, headers);
    }

    @Test
    void order_placed_flows_from_rest_to_the_consumer_and_duplicates_are_ignored() {
        WIREMOCK.stubFor(
                post(urlEqualTo("/authorize"))
                        .willReturn(okJson("{\"status\":\"APPROVED\",\"transactionId\":\"tx-flow\"}")));

        // 1. Place an order over HTTP.
        assertThat(rest.postForEntity("/orders", request("flow-1"), String.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);

        // 2. The relay publishes OrderPlaced; the consumer records it exactly once.
        await().atMost(Duration.ofSeconds(30)).until(() -> inboxCount() == 1);

        // 3. The outbox row is marked SENT after publisher confirms.
        await().atMost(Duration.ofSeconds(10))
                .until(
                        () ->
                                jdbc.queryForObject(
                                                "select count(*) from outbox_events"
                                                        + " where event_type = 'orders.order-placed.v1' and status = 'SENT'",
                                                Integer.class)
                                        == 1);

        // 4. Redeliver the same event; the inbox makes it a no-op.
        String eventId =
                jdbc.queryForObject(
                        "select event_id::text from outbox_events where event_type = 'orders.order-placed.v1' limit 1",
                        String.class);
        rabbitTemplate.convertAndSend(
                EventChannels.EXCHANGE,
                EventChannels.ORDER_PLACED_V1,
                "{}",
                message -> {
                    var props = message.getMessageProperties();
                    props.setHeader("eventId", eventId);
                    props.setHeader("eventType", EventChannels.ORDER_PLACED_V1);
                    props.setHeader("aggregateId", eventId); // unused on the dedup path, must be present
                    return message;
                });

        await()
                .during(Duration.ofSeconds(3))
                .atMost(Duration.ofSeconds(10))
                .until(() -> inboxCount() == 1);
    }
}
