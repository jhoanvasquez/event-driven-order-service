package com.hardcore.orders.domain.event;

import com.hardcore.orders.domain.CorrelationId;
import com.hardcore.orders.domain.EventId;
import com.hardcore.orders.domain.Money;
import com.hardcore.orders.domain.OrderId;
import java.time.Instant;
import java.util.Objects;

/** An order was placed. Recorded in the outbox in the same transaction as the order. */
public record OrderPlaced(
        EventId eventId, Instant occurredAt, OrderId orderId, Money total, CorrelationId correlationId)
        implements OrderEvent {

    public OrderPlaced {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(orderId, "orderId must not be null");
        Objects.requireNonNull(total, "total must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
    }
}
