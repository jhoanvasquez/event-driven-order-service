package com.hardcore.orders.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identity of an {@code Order} aggregate. Self-validating value object.
 *
 * <p>Pure Java: no framework types cross this boundary. See {@code .claude/rules/domain.md}.
 */
public record OrderId(UUID value) {

    public OrderId {
        Objects.requireNonNull(value, "OrderId value must not be null");
    }

    public static OrderId of(String value) {
        return new OrderId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
