package com.hardcore.orders.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.hardcore.orders.application.service.GetOrderService;
import com.hardcore.orders.domain.CorrelationId;
import com.hardcore.orders.domain.Money;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import com.hardcore.orders.domain.OrderLine;
import com.hardcore.orders.domain.Quantity;
import com.hardcore.orders.domain.Sku;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GetOrderServiceTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-11-30T10:00:00Z"), ZoneOffset.UTC);

    private final InMemoryOrderRepository repository = new InMemoryOrderRepository();
    private final GetOrderService service = new GetOrderService(repository);

    @Test
    void returns_a_saved_order() {
        OrderId id = new OrderId(UUID.randomUUID());
        Order order =
                Order.place(
                        id,
                        List.of(OrderLine.of(Sku.of("SKU-1"), Quantity.of(1), Money.of("9.99", "USD"))),
                        CorrelationId.newId(),
                        CLOCK);
        repository.save(order, "key-1", java.util.List.of());

        assertThat(service.getById(id)).contains(order);
    }

    @Test
    void returns_empty_when_the_order_is_unknown() {
        assertThat(service.getById(new OrderId(UUID.randomUUID()))).isEmpty();
    }
}
