package com.hardcore.orders.application.port.in;

import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import java.util.Optional;

/**
 * Inbound (driving) port: fetch an order by id.
 *
 * <p>Returns an empty {@link Optional} when no order exists; the inbound adapter decides how to
 * surface that (a REST adapter returns 404).
 */
public interface GetOrder {

    Optional<Order> getById(OrderId id);
}
