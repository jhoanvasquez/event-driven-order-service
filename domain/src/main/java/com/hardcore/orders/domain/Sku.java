package com.hardcore.orders.domain;

import java.util.Objects;

/**
 * Stock-keeping unit: a validated product code. Self-validating value object.
 */
public record Sku(String value) {

    public Sku {
        Objects.requireNonNull(value, "sku must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException("sku must not be blank");
        }
    }

    public static Sku of(String value) {
        return new Sku(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
