package com.hardcore.orders.domain;

/**
 * Raised when an {@code Order} is asked to make a transition its current state does not allow.
 * A domain rule violation — not a technical error.
 */
public class IllegalOrderTransitionException extends RuntimeException {

    private final OrderStatus from;
    private final OrderStatus to;

    public IllegalOrderTransitionException(OrderStatus from, OrderStatus to) {
        super("illegal order transition: " + from + " -> " + to);
        this.from = from;
        this.to = to;
    }

    public OrderStatus from() {
        return from;
    }

    public OrderStatus to() {
        return to;
    }
}
