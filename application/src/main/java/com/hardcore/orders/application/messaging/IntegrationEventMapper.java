package com.hardcore.orders.application.messaging;

import com.hardcore.orders.application.port.out.IntegrationEvent;
import com.hardcore.orders.domain.event.OrderCancelled;
import com.hardcore.orders.domain.event.OrderEvent;
import com.hardcore.orders.domain.event.OrderPlaced;
import com.hardcore.orders.domain.event.PaymentCaptured;
import com.hardcore.orders.domain.event.PaymentRejected;
import java.math.BigDecimal;
import java.util.List;

/**
 * Maps internal domain events to the public integration-event contract. The pattern-matching switch
 * is exhaustive over the sealed {@link OrderEvent}, so a new domain event will not compile until it
 * has an explicit wire mapping. Payloads are stable records, decoupled from domain types.
 */
public final class IntegrationEventMapper {

    private static final String AGGREGATE_TYPE = "Order";
    private static final int SCHEMA_VERSION = 1;

    private IntegrationEventMapper() {}

    public static List<IntegrationEvent> toIntegrationEvents(List<OrderEvent> events) {
        return events.stream().map(IntegrationEventMapper::toIntegrationEvent).toList();
    }

    public static IntegrationEvent toIntegrationEvent(OrderEvent event) {
        return switch (event) {
            case OrderPlaced e ->
                    envelope(
                            e,
                            EventChannels.ORDER_PLACED_V1,
                            e.correlationId().value(),
                            new OrderPlacedPayload(
                                    e.orderId().toString(),
                                    e.total().amount(),
                                    e.total().currency().getCurrencyCode()));
            case PaymentCaptured e ->
                    envelope(
                            e,
                            EventChannels.PAYMENT_CAPTURED_V1,
                            null,
                            new PaymentCapturedPayload(
                                    e.orderId().toString(),
                                    e.transactionId().value(),
                                    e.amount().amount(),
                                    e.amount().currency().getCurrencyCode()));
            case PaymentRejected e ->
                    envelope(
                            e,
                            EventChannels.PAYMENT_REJECTED_V1,
                            null,
                            new PaymentRejectedPayload(e.orderId().toString(), e.reason()));
            case OrderCancelled e ->
                    envelope(
                            e,
                            EventChannels.ORDER_CANCELLED_V1,
                            null,
                            new OrderCancelledPayload(e.orderId().toString()));
        };
    }

    private static IntegrationEvent envelope(
            OrderEvent event, String eventType, java.util.UUID correlationId, Object payload) {
        return new IntegrationEvent(
                event.eventId().value(),
                eventType,
                event.occurredAt(),
                AGGREGATE_TYPE,
                event.orderId().toString(),
                correlationId != null ? correlationId : event.eventId().value(),
                null,
                SCHEMA_VERSION,
                payload);
    }

    public record OrderPlacedPayload(String orderId, BigDecimal totalAmount, String currency) {}

    public record PaymentCapturedPayload(
            String orderId, String transactionId, BigDecimal amount, String currency) {}

    public record PaymentRejectedPayload(String orderId, String reason) {}

    public record OrderCancelledPayload(String orderId) {}
}
