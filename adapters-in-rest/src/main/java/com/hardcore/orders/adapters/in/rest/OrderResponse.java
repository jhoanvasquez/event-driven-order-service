package com.hardcore.orders.adapters.in.rest;

import com.hardcore.orders.domain.Order;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** Response body representing an order. Built from the domain aggregate; never exposes it directly. */
public record OrderResponse(UUID id, String status, Money total, List<Line> lines) {

    public record Money(BigDecimal amount, String currency) {}

    public record Line(String sku, int quantity, Money unitPrice) {}

    static OrderResponse from(Order order) {
        List<Line> lines =
                order.lines().stream()
                        .map(l -> new Line(l.sku().value(), l.quantity().value(), money(l.unitPrice())))
                        .toList();
        return new OrderResponse(order.id().value(), order.status().name(), money(order.total()), lines);
    }

    private static Money money(com.hardcore.orders.domain.Money m) {
        return new Money(m.amount(), m.currency().getCurrencyCode());
    }
}
