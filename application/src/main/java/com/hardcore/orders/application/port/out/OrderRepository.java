package com.hardcore.orders.application.port.out;

import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import java.util.Optional;

/**
 * Outbound (driven) port for persisting and loading the {@code Order} aggregate. One repository per
 * aggregate root. The implementation lives in an adapter and hides all storage details.
 */
public interface OrderRepository {

    /**
     * Persist a newly placed order together with the idempotency key that produced it. The key is
     * unique: a concurrent duplicate insert is rejected by the store.
     */
    void save(Order order, String idempotencyKey);

    Optional<Order> findById(OrderId id);

    /** The id of the order previously created for this idempotency key, if any. */
    Optional<OrderId> findIdByIdempotencyKey(String idempotencyKey);
}
