package com.hardcore.orders.application.service;

import com.hardcore.orders.application.port.in.GetOrder;
import com.hardcore.orders.application.port.out.OrderRepository;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import java.util.Objects;
import java.util.Optional;

/** Fetches an order by id through the repository port. */
public final class GetOrderService implements GetOrder {

    private final OrderRepository orders;

    public GetOrderService(OrderRepository orders) {
        this.orders = Objects.requireNonNull(orders);
    }

    @Override
    public Optional<Order> getById(OrderId id) {
        Objects.requireNonNull(id, "id must not be null");
        return orders.findById(id);
    }
}
