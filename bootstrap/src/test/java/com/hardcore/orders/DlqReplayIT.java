package com.hardcore.orders;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.hardcore.orders.adapters.in.rest.AdminController.ReplayResponse;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * The full failure-and-recovery story (Week 6 deliverable): a failing gateway sends an order's
 * message to the DLQ; after the gateway recovers, the operator replays the DLQ and the order reaches
 * PAID. The replay is recorded in the audit trail and the operational metrics are exposed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class DlqReplayIT {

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
    @Autowired private RabbitAdmin rabbitAdmin;
    @Autowired private JdbcTemplate jdbc;

    private String placeOrder() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", "replay-1");
        String body =
                "{ \"lines\": [ { \"sku\": \"SKU-1\", \"quantity\": 1,"
                        + " \"unitPrice\": { \"amount\": 10.00, \"currency\": \"USD\" } } ] }";
        return rest.postForEntity("/orders", new HttpEntity<>(body, headers), String.class)
                .getHeaders()
                .getLocation()
                .getPath();
    }

    private long dlqDepth() {
        var info = rabbitAdmin.getQueueInfo(EventChannels.PAYMENT_REQUESTED_DLQ);
        return info == null ? 0 : info.getMessageCount();
    }

    @Test
    void admin_endpoints_require_authentication() {
        assertThat(
                        rest.postForEntity("/admin/dlq/replay", null, String.class)
                                .getStatusCode()
                                .value())
                .isEqualTo(401);
    }

    @Test
    void a_parked_message_is_replayed_and_the_order_completes() {
        // 1. Gateway is down: the order's message ends up in the DLQ.
        WIREMOCK.stubFor(post(urlEqualTo("/authorize")).willReturn(aResponse().withStatus(503)));
        String order = placeOrder();
        await().atMost(Duration.ofSeconds(40)).until(() -> dlqDepth() >= 1);

        // 2. Gateway recovers; the operator replays the DLQ.
        WIREMOCK.resetAll();
        WIREMOCK.stubFor(
                post(urlEqualTo("/authorize"))
                        .willReturn(okJson("{\"status\":\"APPROVED\",\"transactionId\":\"tx-replay\"}")));

        ReplayResponse replay =
                rest.withBasicAuth("admin", "admin")
                        .postForObject("/admin/dlq/replay", null, ReplayResponse.class);
        assertThat(replay.replayed()).isEqualTo(1);

        // 3. The replayed order now reaches PAID.
        await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> rest.getForObject(order, String.class).contains("\"status\":\"PAID\""));

        // 4. The replay is audited and the operational metrics are exposed.
        Integer audits =
                jdbc.queryForObject("select count(*) from dlq_replay_audit", Integer.class);
        assertThat(audits).isEqualTo(1);

        TestRestTemplate admin = rest.withBasicAuth("admin", "admin");
        assertThat(admin.getForObject("/actuator/metrics/orders.outbox.pending", String.class))
                .contains("orders.outbox.pending");
        assertThat(admin.getForObject("/actuator/metrics/orders.dlq.depth", String.class))
                .contains("orders.dlq.depth");
    }
}
