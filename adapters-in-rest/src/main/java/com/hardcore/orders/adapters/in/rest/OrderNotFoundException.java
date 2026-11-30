package com.hardcore.orders.adapters.in.rest;

import java.util.UUID;

/** Raised when a requested order does not exist. Mapped to a 404 Problem Details response. */
class OrderNotFoundException extends RuntimeException {

    OrderNotFoundException(UUID id) {
        super("order not found: " + id);
    }
}
