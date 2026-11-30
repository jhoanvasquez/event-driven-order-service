package com.hardcore.orders.application.port.in;

import com.hardcore.orders.domain.OrderId;

/**
 * Inbound (driving) port: process payment for a placed order. Invoked by the payment consumer when
 * it receives an {@code OrderPlaced} event.
 */
public interface ProcessPayment {

    void processPaymentFor(OrderId orderId);
}
