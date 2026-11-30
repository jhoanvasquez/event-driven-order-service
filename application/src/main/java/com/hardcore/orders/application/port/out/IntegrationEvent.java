package com.hardcore.orders.application.port.out;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * The public, versioned event published to the broker — mapped from an internal domain event so
 * refactors inside the domain never change the wire contract. The {@code payload} is a stable,
 * serializable record owned by the mapping; it never exposes domain objects directly.
 *
 * <p>This envelope is what the transactional outbox stores and the relay publishes. Every message
 * carries the metadata needed for routing, idempotency, and tracing.
 */
public record IntegrationEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        String aggregateType,
        String aggregateId,
        UUID correlationId,
        UUID causationId,
        int schemaVersion,
        Object payload) {

    public IntegrationEvent {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(eventType, "eventType must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(aggregateType, "aggregateType must not be null");
        Objects.requireNonNull(aggregateId, "aggregateId must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
        // causationId is nullable: a root event (OrderPlaced) has no causing event.
    }
}
