package com.hardcore.orders.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Ties a REST request to every event and log line it causes, across contexts and the broker.
 */
public record CorrelationId(UUID value) {

    public CorrelationId {
        Objects.requireNonNull(value, "CorrelationId value must not be null");
    }

    public static CorrelationId newId() {
        return new CorrelationId(UUID.randomUUID());
    }

    public static CorrelationId of(String value) {
        return new CorrelationId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
