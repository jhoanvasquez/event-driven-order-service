package com.hardcore.orders.adapters.out.persistence;

import com.hardcore.orders.domain.CorrelationId;
import com.hardcore.orders.domain.Money;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import com.hardcore.orders.domain.OrderLine;
import com.hardcore.orders.domain.OrderStatus;
import com.hardcore.orders.domain.Quantity;
import com.hardcore.orders.domain.Sku;
import java.util.Currency;
import java.util.List;

/** Translates between the {@code Order} aggregate and its JPA persistence model, both ways. */
final class OrderMapper {

    OrderEntity toEntity(Order order, String idempotencyKey) {
        OrderEntity entity = new OrderEntity();
        entity.setId(order.id().value());
        entity.setStatus(order.status().name());
        entity.setCorrelationId(order.correlationId().value());
        entity.setIdempotencyKey(idempotencyKey);
        entity.setLines(order.lines().stream().map(OrderMapper::toLineData).toList());
        return entity;
    }

    Order toDomain(OrderEntity entity) {
        List<OrderLine> lines = entity.getLines().stream().map(OrderMapper::toDomainLine).toList();
        return Order.reconstitute(
                new OrderId(entity.getId()),
                lines,
                OrderStatus.valueOf(entity.getStatus()),
                new CorrelationId(entity.getCorrelationId()));
    }

    private static OrderLineData toLineData(OrderLine line) {
        return new OrderLineData(
                line.sku().value(),
                line.quantity().value(),
                line.unitPrice().amount(),
                line.unitPrice().currency().getCurrencyCode());
    }

    private static OrderLine toDomainLine(OrderLineData data) {
        return OrderLine.of(
                Sku.of(data.getSku()),
                Quantity.of(data.getQuantity()),
                Money.of(data.getUnitPriceAmount(), Currency.getInstance(data.getUnitPriceCurrency())));
    }
}
