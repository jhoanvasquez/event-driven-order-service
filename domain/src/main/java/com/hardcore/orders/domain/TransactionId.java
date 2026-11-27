package com.hardcore.orders.domain;

import java.util.Objects;

/**
 * Identifier returned by the payment gateway for a captured payment. Opaque to the domain.
 */
public record TransactionId(String value) {

    public TransactionId {
        Objects.requireNonNull(value, "TransactionId value must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("TransactionId must not be blank");
        }
    }

    public static TransactionId of(String value) {
        return new TransactionId(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
