package com.hardcore.orders.application.port.in;

import com.hardcore.orders.domain.CorrelationId;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Command to place a new order. A plain carrier of validated primitives from the edge; the use case
 * turns it into domain objects. The {@code idempotencyKey} makes client retries safe.
 */
public record PlaceOrderCommand(
        String idempotencyKey, CorrelationId correlationId, List<Line> lines) {

    public PlaceOrderCommand {
        Objects.requireNonNull(idempotencyKey, "idempotencyKey must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(lines, "lines must not be null");
        if (idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("idempotencyKey must not be blank");
        }
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("an order must have at least one line");
        }
        lines = List.copyOf(lines);
    }

    /** A requested line item, still in primitive form. */
    public record Line(String sku, int quantity, BigDecimal unitPriceAmount, String currencyCode) {
        public Line {
            Objects.requireNonNull(sku, "sku must not be null");
            Objects.requireNonNull(unitPriceAmount, "unitPriceAmount must not be null");
            Objects.requireNonNull(currencyCode, "currencyCode must not be null");
        }
    }
}
