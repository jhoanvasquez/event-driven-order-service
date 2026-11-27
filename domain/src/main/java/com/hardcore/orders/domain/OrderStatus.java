package com.hardcore.orders.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The order lifecycle and its legal transitions.
 *
 * <pre>
 *   PLACED → PAYMENT_PENDING → PAID → CONFIRMED
 *              │        │
 *              ▼        ▼
 *         CANCELLED  PAYMENT_FAILED        (PAYMENT_FAILED, CANCELLED and CONFIRMED are terminal)
 * </pre>
 *
 * The allowed transitions live here so the rule is in one place and testable; the {@code Order}
 * aggregate consults {@link #canTransitionTo(OrderStatus)} before changing state.
 */
public enum OrderStatus {
    PLACED,
    PAYMENT_PENDING,
    PAID,
    CONFIRMED,
    PAYMENT_FAILED,
    CANCELLED;

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            PLACED, EnumSet.of(PAYMENT_PENDING, CANCELLED),
            PAYMENT_PENDING, EnumSet.of(PAID, PAYMENT_FAILED, CANCELLED),
            PAID, EnumSet.of(CONFIRMED),
            CONFIRMED, EnumSet.noneOf(OrderStatus.class),
            PAYMENT_FAILED, EnumSet.noneOf(OrderStatus.class),
            CANCELLED, EnumSet.noneOf(OrderStatus.class));

    public boolean canTransitionTo(OrderStatus target) {
        return ALLOWED.get(this).contains(target);
    }

    public boolean isTerminal() {
        return ALLOWED.get(this).isEmpty();
    }
}
