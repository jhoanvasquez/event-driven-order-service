package com.hardcore.orders.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Unique identity of a domain event. Used for idempotency (the inbox) downstream.
 */
public record EventId(UUID value) {

    public EventId {
        Objects.requireNonNull(value, "EventId value must not be null");
    }

    public static EventId newId() {
        return new EventId(UUID.randomUUID());
    }

    public static EventId of(String value) {
        return new EventId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
