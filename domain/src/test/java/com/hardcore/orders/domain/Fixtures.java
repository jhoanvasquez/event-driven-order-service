package com.hardcore.orders.domain;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

/** Readable test data builders for the domain. Not production code. */
final class Fixtures {

    static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-11-26T12:00:00Z"), ZoneOffset.UTC);

    private Fixtures() {}

    static Money usd(String amount) {
        return Money.of(amount, "USD");
    }

    static OrderLine line(String sku, int qty, String unitPriceUsd) {
        return OrderLine.of(Sku.of(sku), Quantity.of(qty), usd(unitPriceUsd));
    }

    /** A placed order with two USD lines; total = 2*10.00 + 1*5.50 = 25.50 USD. */
    static Order placedOrder() {
        return Order.place(
                new OrderId(java.util.UUID.randomUUID()),
                List.of(line("SKU-1", 2, "10.00"), line("SKU-2", 1, "5.50")),
                CorrelationId.newId(),
                FIXED_CLOCK);
    }

    /** A placed order advanced to PAYMENT_PENDING, ready for a payment outcome. */
    static Order pendingOrder() {
        Order order = placedOrder();
        order.pullDomainEvents();
        order.markPaymentPending();
        return order;
    }
}
