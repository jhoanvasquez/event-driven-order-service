package com.hardcore.orders.domain;

import java.util.Objects;

/**
 * A line item within the {@code Order} aggregate: a product, how many, and its unit price.
 *
 * <p>Modelled as an immutable value object (a record): lines have no independent lifecycle outside
 * their order, so identity is not needed here. The aggregate owns and validates them.
 */
public record OrderLine(Sku sku, Quantity quantity, Money unitPrice) {

    public OrderLine {
        Objects.requireNonNull(sku, "sku must not be null");
        Objects.requireNonNull(quantity, "quantity must not be null");
        Objects.requireNonNull(unitPrice, "unitPrice must not be null");
    }

    public static OrderLine of(Sku sku, Quantity quantity, Money unitPrice) {
        return new OrderLine(sku, quantity, unitPrice);
    }

    /** Unit price multiplied by quantity. */
    public Money lineTotal() {
        return unitPrice.times(quantity.value());
    }
}
