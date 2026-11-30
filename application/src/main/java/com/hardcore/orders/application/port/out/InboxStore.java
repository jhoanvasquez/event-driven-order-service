package com.hardcore.orders.application.port.out;

import java.util.UUID;

/**
 * Outbound port that makes consumers idempotent under at-least-once delivery. The handler records a
 * processed {@code eventId} and the store reports whether it was new.
 */
public interface InboxStore {

    /**
     * Record that {@code eventId} is being processed. Returns {@code true} if this is the first time
     * (process it) or {@code false} if it was already recorded (a duplicate — ignore it). Runs inside
     * the consumer's transaction.
     */
    boolean registerIfNew(UUID eventId, String eventType);
}
