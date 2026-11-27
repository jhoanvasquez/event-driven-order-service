package com.hardcore.orders.domain.event;

import com.hardcore.orders.domain.EventId;
import com.hardcore.orders.domain.OrderId;
import java.time.Instant;
import java.util.Objects;

/** The order was cancelled before payment completed. */
public record OrderCancelled(EventId eventId, Instant occurredAt, OrderId orderId)
        implements OrderEvent {

    public OrderCancelled {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(orderId, "orderId must not be null");
    }
}
