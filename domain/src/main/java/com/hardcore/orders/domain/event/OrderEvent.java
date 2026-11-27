package com.hardcore.orders.domain.event;

import com.hardcore.orders.domain.EventId;
import com.hardcore.orders.domain.OrderId;
import java.time.Instant;

/**
 * A domain event: an immutable, past-tense fact raised by the {@code Order} aggregate.
 *
 * <p>Sealed so a pattern-matching {@code switch} over the permitted subtypes is exhaustive — the
 * compiler forces every case to be handled. Domain events carry no framework types and are mapped
 * to versioned integration events in the outbound adapter.
 */
public sealed interface OrderEvent
        permits OrderPlaced, PaymentCaptured, PaymentRejected, OrderCancelled {

    EventId eventId();

    Instant occurredAt();

    OrderId orderId();
}
