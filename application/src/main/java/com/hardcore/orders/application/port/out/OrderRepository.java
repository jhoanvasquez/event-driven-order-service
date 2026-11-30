package com.hardcore.orders.application.port.out;

import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import java.util.List;
import java.util.Optional;

/**
 * Outbound (driven) port for persisting and loading the {@code Order} aggregate. One repository per
 * aggregate root. The implementation lives in an adapter and hides all storage details.
 */
public interface OrderRepository {

    /**
     * Persist a newly placed order, its idempotency key, and its integration events in a single
     * transaction (the transactional outbox). State change and events commit atomically, so the
     * events can never be lost or published without the state change. The key is unique: a
     * concurrent duplicate insert is rejected by the store.
     */
    void save(Order order, String idempotencyKey, List<IntegrationEvent> events);

    /**
     * Persist a state change to an existing order and append its new integration events to the
     * outbox, atomically. Used by the payment flow. Optimistic locking guards concurrent updates.
     */
    void update(Order order, List<IntegrationEvent> events);

    Optional<Order> findById(OrderId id);

    /** The id of the order previously created for this idempotency key, if any. */
    Optional<OrderId> findIdByIdempotencyKey(String idempotencyKey);
}
