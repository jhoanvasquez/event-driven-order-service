package com.hardcore.orders.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Outbound port the relay uses to drain the transactional outbox: read pending events and mark them
 * published once the broker has confirmed them. Writing the outbox happens inside
 * {@link OrderRepository#save} so it shares the order's transaction.
 */
public interface OutboxStore {

    /** Pending events, oldest first, up to {@code limit}. */
    List<StoredEvent> fetchPending(int limit);

    /** Mark an event as published after the broker confirmed it. Safe to call more than once. */
    void markPublished(UUID eventId);

    /** Number of events still waiting to be published (outbox backlog). */
    long countPending();

    /**
     * A persisted integration event ready to publish. The payload is already serialised JSON, so the
     * relay ships it verbatim without re-deriving the contract.
     */
    record StoredEvent(
            UUID eventId,
            String eventType,
            Instant occurredAt,
            String aggregateType,
            String aggregateId,
            UUID correlationId,
            UUID causationId,
            int schemaVersion,
            String payloadJson) {}
}
