package com.hardcore.orders.domain;

/**
 * A positive count of a line item. Self-validating value object.
 */
public record Quantity(int value) {

    public Quantity {
        if (value <= 0) {
            throw new IllegalArgumentException("quantity must be > 0, was " + value);
        }
    }

    public static Quantity of(int value) {
        return new Quantity(value);
    }
}
