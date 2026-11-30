package com.hardcore.orders.application;

import com.hardcore.orders.application.port.out.IntegrationEvent;
import com.hardcore.orders.application.port.out.OrderRepository;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** In-memory fake of the repository port for application tests. Not production code. */
final class InMemoryOrderRepository implements OrderRepository {

    private final Map<OrderId, Order> byId = new HashMap<>();
    private final Map<String, OrderId> byIdempotencyKey = new HashMap<>();
    private final List<IntegrationEvent> outbox = new ArrayList<>();

    @Override
    public void save(Order order, String idempotencyKey, List<IntegrationEvent> events) {
        if (byIdempotencyKey.containsKey(idempotencyKey)) {
            throw new IllegalStateException("duplicate idempotency key: " + idempotencyKey);
        }
        byId.put(order.id(), order);
        byIdempotencyKey.put(idempotencyKey, order.id());
        outbox.addAll(events);
    }

    @Override
    public void update(Order order, List<IntegrationEvent> events) {
        byId.put(order.id(), order);
        outbox.addAll(events);
    }

    List<IntegrationEvent> outbox() {
        return List.copyOf(outbox);
    }

    @Override
    public Optional<Order> findById(OrderId id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public Optional<OrderId> findIdByIdempotencyKey(String idempotencyKey) {
        return Optional.ofNullable(byIdempotencyKey.get(idempotencyKey));
    }

    int count() {
        return byId.size();
    }
}
