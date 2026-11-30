package com.hardcore.orders.adapters.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.hardcore.orders.application.messaging.IntegrationEventMapper;
import com.hardcore.orders.application.port.out.IntegrationEvent;
import com.hardcore.orders.application.port.out.OutboxStore;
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
 * Integration test for the persistence adapters against a real Postgres (Testcontainers). Flyway
 * creates the schema and Hibernate validates the entities against it. Covers the order repository,
 * the transactional outbox, and the inbox.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({OrderRepositoryAdapter.class, OutboxStoreAdapter.class, InboxStoreAdapter.class})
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
    @Autowired private OutboxStore outboxStore;
    @Autowired private InboxStoreAdapter inboxStore;
    @Autowired private OutboxJpaRepository outboxJpa;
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

    private void save(Order order, String key) {
        List<IntegrationEvent> events =
                IntegrationEventMapper.toIntegrationEvents(order.pullDomainEvents());
        repository.save(order, key, events);
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void saves_the_order_and_its_event_atomically() {
        OrderId id = new OrderId(UUID.randomUUID());

        save(placed(id), "key-1");

        Order loaded = repository.findById(id).orElseThrow();
        assertThat(loaded.status()).isEqualTo(OrderStatus.PLACED);
        assertThat(loaded.total()).isEqualTo(Money.of("25.50", "USD"));

        // The OrderPlaced event landed in the outbox in the same transaction.
        assertThat(outboxJpa.findAll())
                .singleElement()
                .satisfies(
                        e -> {
                            assertThat(e.getEventType()).isEqualTo("orders.order-placed.v1");
                            assertThat(e.getStatus()).isEqualTo("PENDING");
                            assertThat(e.getAggregateId()).isEqualTo(id.toString());
                        });
    }

    @Test
    void fetch_pending_returns_the_event_and_mark_published_removes_it() {
        OrderId id = new OrderId(UUID.randomUUID());
        save(placed(id), "key-2");

        List<OutboxStore.StoredEvent> pending = outboxStore.fetchPending(10);
        assertThat(pending).singleElement().satisfies(e -> assertThat(e.payloadJson()).contains("25.50"));

        outboxStore.markPublished(pending.get(0).eventId());
        entityManager.flush();
        entityManager.clear();

        assertThat(outboxStore.fetchPending(10)).isEmpty();
    }

    @Test
    void inbox_registers_an_event_once_then_reports_duplicates() {
        UUID eventId = UUID.randomUUID();

        assertThat(inboxStore.registerIfNew(eventId, "orders.order-placed.v1")).isTrue();
        entityManager.flush();

        assertThat(inboxStore.registerIfNew(eventId, "orders.order-placed.v1")).isFalse();
    }

    @Test
    void resolves_an_order_id_by_its_idempotency_key() {
        OrderId id = new OrderId(UUID.randomUUID());
        save(placed(id), "key-3");

        assertThat(repository.findIdByIdempotencyKey("key-3")).contains(id);
        assertThat(repository.findIdByIdempotencyKey("missing")).isEmpty();
    }

    @Test
    void returns_empty_for_an_unknown_id() {
        assertThat(repository.findById(new OrderId(UUID.randomUUID()))).isEmpty();
    }
}
