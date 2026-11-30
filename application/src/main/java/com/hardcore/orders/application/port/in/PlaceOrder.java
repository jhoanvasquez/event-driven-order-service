package com.hardcore.orders.application.port.in;

import com.hardcore.orders.domain.OrderId;

/**
 * Inbound (driving) port: place a new order.
 *
 * <p>Idempotent on {@link PlaceOrderCommand#idempotencyKey()} — calling it twice with the same key
 * returns the same {@link OrderId} and creates a single order.
 */
public interface PlaceOrder {

    OrderId place(PlaceOrderCommand command);
}
