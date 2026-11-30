package com.hardcore.orders.application.service;

import com.hardcore.orders.application.messaging.IntegrationEventMapper;
import com.hardcore.orders.application.port.in.PlaceOrder;
import com.hardcore.orders.application.port.in.PlaceOrderCommand;
import com.hardcore.orders.application.port.out.IdGenerator;
import com.hardcore.orders.application.port.out.IntegrationEvent;
import com.hardcore.orders.application.port.out.OrderRepository;
import com.hardcore.orders.domain.Money;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import com.hardcore.orders.domain.OrderLine;
import com.hardcore.orders.domain.Quantity;
import com.hardcore.orders.domain.Sku;
import java.time.Clock;
import java.util.Currency;
import java.util.List;
import java.util.Objects;

/**
 * Places an order: validates idempotency, builds the aggregate, and persists it.
 *
 * <p>A plain class with constructor injection — no framework. The composition root (bootstrap) wires
 * the concrete ports and the {@link Clock}. Idempotency is a two-part guard: this fast check avoids
 * duplicate work, and the store's unique key is the real safety net under concurrency.
 */
public final class PlaceOrderService implements PlaceOrder {

    private final OrderRepository orders;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public PlaceOrderService(OrderRepository orders, IdGenerator idGenerator, Clock clock) {
        this.orders = Objects.requireNonNull(orders);
        this.idGenerator = Objects.requireNonNull(idGenerator);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public OrderId place(PlaceOrderCommand command) {
        Objects.requireNonNull(command, "command must not be null");

        return orders.findIdByIdempotencyKey(command.idempotencyKey())
                .orElseGet(() -> createAndSave(command));
    }

    private OrderId createAndSave(PlaceOrderCommand command) {
        OrderId id = idGenerator.newOrderId();
        List<OrderLine> lines = command.lines().stream().map(PlaceOrderService::toDomainLine).toList();

        Order order = Order.place(id, lines, command.correlationId(), clock);

        // Pull the domain events and map them to the public contract; persisted with the order so
        // state change and events commit atomically (transactional outbox).
        List<IntegrationEvent> events =
                IntegrationEventMapper.toIntegrationEvents(order.pullDomainEvents());
        orders.save(order, command.idempotencyKey(), events);
        return id;
    }

    private static OrderLine toDomainLine(PlaceOrderCommand.Line line) {
        return OrderLine.of(
                Sku.of(line.sku()),
                Quantity.of(line.quantity()),
                Money.of(line.unitPriceAmount(), Currency.getInstance(line.currencyCode())));
    }
}
