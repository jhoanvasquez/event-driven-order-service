package com.hardcore.orders.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.hardcore.orders.application.port.in.PlaceOrderCommand;
import com.hardcore.orders.application.port.in.PlaceOrderCommand.Line;
import com.hardcore.orders.application.port.out.IdGenerator;
import com.hardcore.orders.application.service.PlaceOrderService;
import com.hardcore.orders.domain.CorrelationId;
import com.hardcore.orders.domain.Money;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import com.hardcore.orders.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PlaceOrderServiceTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneOffset.UTC);

    private final InMemoryOrderRepository repository = new InMemoryOrderRepository();

    /** Hands out preset ids so assertions are deterministic. */
    private static IdGenerator idsReturning(OrderId... ids) {
        var queue = new java.util.ArrayDeque<>(List.of(ids));
        return queue::removeFirst;
    }

    private static PlaceOrderCommand command(String idempotencyKey) {
        return new PlaceOrderCommand(
                idempotencyKey,
                CorrelationId.newId(),
                List.of(new Line("SKU-1", 2, new BigDecimal("10.00"), "USD")));
    }

    @Test
    void places_an_order_and_persists_it() {
        OrderId id = new OrderId(UUID.randomUUID());
        var service = new PlaceOrderService(repository, idsReturning(id), CLOCK);

        OrderId result = service.place(command("key-1"));

        assertThat(result).isEqualTo(id);
        Order saved = repository.findById(id).orElseThrow();
        assertThat(saved.status()).isEqualTo(OrderStatus.PLACED);
        assertThat(saved.total()).isEqualTo(Money.of("20.00", "USD"));
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void writes_an_order_placed_event_to_the_outbox() {
        OrderId id = new OrderId(UUID.randomUUID());
        var service = new PlaceOrderService(repository, idsReturning(id), CLOCK);

        service.place(command("key-1"));

        assertThat(repository.outbox())
                .singleElement()
                .satisfies(
                        e -> {
                            assertThat(e.eventType()).isEqualTo("orders.order-placed.v1");
                            assertThat(e.aggregateId()).isEqualTo(id.toString());
                            assertThat(e.payload())
                                    .isInstanceOf(
                                            com.hardcore.orders.application.messaging.IntegrationEventMapper
                                                    .OrderPlacedPayload.class);
                        });
    }

    @Test
    void is_idempotent_on_the_idempotency_key() {
        OrderId first = new OrderId(UUID.randomUUID());
        OrderId second = new OrderId(UUID.randomUUID());
        var service = new PlaceOrderService(repository, idsReturning(first, second), CLOCK);

        OrderId a = service.place(command("same-key"));
        OrderId b = service.place(command("same-key"));

        assertThat(a).isEqualTo(b).isEqualTo(first);
        assertThat(repository.count()).isEqualTo(1); // the second id was never used
    }

    @Test
    void different_keys_create_distinct_orders() {
        OrderId first = new OrderId(UUID.randomUUID());
        OrderId second = new OrderId(UUID.randomUUID());
        var service = new PlaceOrderService(repository, idsReturning(first, second), CLOCK);

        service.place(command("key-a"));
        service.place(command("key-b"));

        assertThat(repository.count()).isEqualTo(2);
    }
}
