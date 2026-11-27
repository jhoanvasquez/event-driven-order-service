package com.hardcore.orders.domain.event;

import com.hardcore.orders.domain.EventId;
import com.hardcore.orders.domain.OrderId;
import java.time.Instant;
import java.util.Objects;

/** Payment was rejected for a business reason; the order moves to PAYMENT_FAILED. */
public record PaymentRejected(EventId eventId, Instant occurredAt, OrderId orderId, String reason)
        implements OrderEvent {

    public PaymentRejected {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(orderId, "orderId must not be null");
        Objects.requireNonNull(reason, "reason must not be null");
        if (reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }
    }
}
