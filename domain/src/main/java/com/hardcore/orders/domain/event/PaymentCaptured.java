package com.hardcore.orders.domain.event;

import com.hardcore.orders.domain.EventId;
import com.hardcore.orders.domain.Money;
import com.hardcore.orders.domain.OrderId;
import com.hardcore.orders.domain.TransactionId;
import java.time.Instant;
import java.util.Objects;

/** The gateway captured payment for the order; the order moves to PAID. */
public record PaymentCaptured(
        EventId eventId, Instant occurredAt, OrderId orderId, TransactionId transactionId, Money amount)
        implements OrderEvent {

    public PaymentCaptured {
        Objects.requireNonNull(eventId, "eventId must not be null");
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");
        Objects.requireNonNull(orderId, "orderId must not be null");
        Objects.requireNonNull(transactionId, "transactionId must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
    }
}
