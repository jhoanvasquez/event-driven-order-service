package com.hardcore.orders;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * End-to-end slice over REST + persistence against a real Postgres (the Week 3 deliverable). The
 * outbox relay and message listeners are turned off here so this test needs no broker; the event
 * flow is covered end-to-end by {@link OrderEventFlowIT}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@TestPropertySource(
        properties = {
            "order-service.outbox.poll-interval-ms=3600000",
            "spring.rabbitmq.listener.simple.auto-startup=false"
        })
class OrderE2EIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private TestRestTemplate rest;

    private static final String BODY =
            """
            { "lines": [ { "sku": "SKU-1", "quantity": 2,
                           "unitPrice": { "amount": 10.00, "currency": "USD" } } ] }
            """;

    private HttpEntity<String> request(String idempotencyKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Idempotency-Key", idempotencyKey);
        return new HttpEntity<>(BODY, headers);
    }

    @Test
    void places_an_order_and_fetches_it_back() {
        ResponseEntity<String> created = rest.postForEntity("/orders", request("e2e-1"), String.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String location = created.getHeaders().getLocation().getPath();
        assertThat(location).startsWith("/orders/");

        ResponseEntity<String> fetched = rest.getForEntity(location, String.class);
        assertThat(fetched.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(fetched.getBody()).contains("\"status\":\"PLACED\"").contains("\"amount\":20.00");
    }

    @Test
    void replaying_the_same_idempotency_key_returns_the_same_order() {
        String location1 =
                rest.postForEntity("/orders", request("e2e-dup"), String.class)
                        .getHeaders()
                        .getLocation()
                        .getPath();
        String location2 =
                rest.postForEntity("/orders", request("e2e-dup"), String.class)
                        .getHeaders()
                        .getLocation()
                        .getPath();

        assertThat(location1).isEqualTo(location2);
    }

    @Test
    void unknown_order_returns_404() {
        ResponseEntity<String> response =
                rest.getForEntity("/orders/00000000-0000-0000-0000-000000000000", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
