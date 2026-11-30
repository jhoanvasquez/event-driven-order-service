package com.hardcore.orders.adapters.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.hardcore.orders.domain.CorrelationId;
import com.hardcore.orders.domain.Money;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import com.hardcore.orders.domain.OrderLine;
import com.hardcore.orders.domain.OrderStatus;
import com.hardcore.orders.domain.Quantity;
import com.hardcore.orders.domain.Sku;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration test for the persistence adapter against a real Postgres (Testcontainers). Flyway
 * creates the schema and Hibernate validates the entities against it ({@code ddl-auto=validate}).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(OrderRepositoryAdapter.class)
@Testcontainers
@TestPropertySource(
        properties = {
            "spring.jpa.hibernate.ddl-auto=validate",
            "spring.flyway.enabled=true"
        })
class OrderRepositoryAdapterIT {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneOffset.UTC);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired private OrderRepositoryAdapter repository;
    @Autowired private TestEntityManager entityManager;

    private static Order placed(OrderId id) {
        return Order.place(
                id,
                List.of(
                        OrderLine.of(Sku.of("SKU-1"), Quantity.of(2), Money.of("10.00", "USD")),
                        OrderLine.of(Sku.of("SKU-2"), Quantity.of(1), Money.of("5.50", "USD"))),
                CorrelationId.newId(),
                CLOCK);
    }

    @Test
    void saves_and_reloads_an_order_from_the_database() {
        OrderId id = new OrderId(UUID.randomUUID());

        repository.save(placed(id), "key-1");
        entityManager.flush();
        entityManager.clear(); // force a real read, not the persistence-context cache

        Order loaded = repository.findById(id).orElseThrow();
        assertThat(loaded.id()).isEqualTo(id);
        assertThat(loaded.status()).isEqualTo(OrderStatus.PLACED);
        assertThat(loaded.total()).isEqualTo(Money.of("25.50", "USD"));
        assertThat(loaded.lines()).hasSize(2);
    }

    @Test
    void resolves_an_order_id_by_its_idempotency_key() {
        OrderId id = new OrderId(UUID.randomUUID());
        repository.save(placed(id), "key-2");
        entityManager.flush();

        assertThat(repository.findIdByIdempotencyKey("key-2")).contains(id);
        assertThat(repository.findIdByIdempotencyKey("missing")).isEmpty();
    }

    @Test
    void returns_empty_for_an_unknown_id() {
        assertThat(repository.findById(new OrderId(UUID.randomUUID()))).isEmpty();
    }
}
