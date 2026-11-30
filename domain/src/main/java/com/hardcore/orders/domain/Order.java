package com.hardcore.orders.domain;

import com.hardcore.orders.domain.event.OrderCancelled;
import com.hardcore.orders.domain.event.OrderEvent;
import com.hardcore.orders.domain.event.OrderPlaced;
import com.hardcore.orders.domain.event.PaymentCaptured;
import com.hardcore.orders.domain.event.PaymentRejected;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The {@code Order} aggregate root. Owns its lines and enforces its invariants: at least one line,
 * a single currency across lines, and only legal lifecycle transitions.
 *
 * <p>An aggregate has mutable lifecycle state, so it is a class, not a record. Business operations
 * are intention-revealing methods ({@code place}, {@code markPaid}, ...) that guard the transition
 * and record a domain event. The application layer calls {@link #pullDomainEvents()} to hand the
 * recorded events to the transactional outbox.
 *
 * <p>Time is supplied as a {@link Clock} (pure JDK) so event timestamps are deterministic in tests.
 */
public final class Order {

    private final OrderId id;
    private final List<OrderLine> lines;
    private final Money total;
    private final CorrelationId correlationId;
    private OrderStatus status;

    private final List<OrderEvent> domainEvents = new ArrayList<>();

    private Order(
            OrderId id,
            List<OrderLine> lines,
            Money total,
            CorrelationId correlationId,
            OrderStatus status) {
        this.id = id;
        this.lines = lines;
        this.total = total;
        this.correlationId = correlationId;
        this.status = status;
    }

    /**
     * Factory: create a placed order from its lines. Enforces creation invariants and records an
     * {@link OrderPlaced} event.
     *
     * @throws IllegalArgumentException if there are no lines or the lines mix currencies
     */
    public static Order place(
            OrderId id, List<OrderLine> lines, CorrelationId correlationId, Clock clock) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(lines, "lines must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(clock, "clock must not be null");
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("an order must have at least one line");
        }

        List<OrderLine> safeLines = List.copyOf(lines);
        Money total = computeTotal(safeLines); // throws on currency mismatch

        Order order = new Order(id, safeLines, total, correlationId, OrderStatus.PLACED);
        order.recordEvent(new OrderPlaced(EventId.newId(), clock.instant(), id, total, correlationId));
        return order;
    }

    /**
     * Rebuild an order from persisted state, for the persistence adapter only. Unlike
     * {@link #place}, this does <strong>not</strong> raise any domain event and accepts an
     * arbitrary (already-reached) {@link OrderStatus}. The total is recomputed from the lines so it
     * stays a single source of truth. Never call this from business code.
     */
    public static Order reconstitute(
            OrderId id, List<OrderLine> lines, OrderStatus status, CorrelationId correlationId) {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(lines, "lines must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("a reconstituted order must have at least one line");
        }
        List<OrderLine> safeLines = List.copyOf(lines);
        return new Order(id, safeLines, computeTotal(safeLines), correlationId, status);
    }

    private static Money computeTotal(List<OrderLine> lines) {
        Money total = lines.get(0).lineTotal();
        for (int i = 1; i < lines.size(); i++) {
            total = total.plus(lines.get(i).lineTotal()); // enforces a single currency
        }
        return total;
    }

    /** Move to PAYMENT_PENDING once the payment flow has been requested. */
    public void markPaymentPending() {
        transitionTo(OrderStatus.PAYMENT_PENDING);
    }

    /** Record a successful capture and move to PAID. */
    public void markPaid(TransactionId transactionId, Clock clock) {
        Objects.requireNonNull(transactionId, "transactionId must not be null");
        Objects.requireNonNull(clock, "clock must not be null");
        transitionTo(OrderStatus.PAID);
        recordEvent(new PaymentCaptured(EventId.newId(), clock.instant(), id, transactionId, total));
    }

    /** Record a business rejection and move to PAYMENT_FAILED. */
    public void markPaymentFailed(String reason, Clock clock) {
        Objects.requireNonNull(reason, "reason must not be null");
        Objects.requireNonNull(clock, "clock must not be null");
        transitionTo(OrderStatus.PAYMENT_FAILED);
        recordEvent(new PaymentRejected(EventId.newId(), clock.instant(), id, reason));
    }

    /** Confirm a paid order. */
    public void confirm() {
        transitionTo(OrderStatus.CONFIRMED);
    }

    /** Cancel an order that has not yet been paid. */
    public void cancel(Clock clock) {
        Objects.requireNonNull(clock, "clock must not be null");
        transitionTo(OrderStatus.CANCELLED);
        recordEvent(new OrderCancelled(EventId.newId(), clock.instant(), id));
    }

    private void transitionTo(OrderStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalOrderTransitionException(status, target);
        }
        this.status = target;
    }

    private void recordEvent(OrderEvent event) {
        domainEvents.add(event);
    }

    /**
     * Return the domain events recorded since the last pull and clear them. The application layer
     * calls this to hand the events to the outbox within the same transaction.
     */
    public List<OrderEvent> pullDomainEvents() {
        List<OrderEvent> pulled = List.copyOf(domainEvents);
        domainEvents.clear();
        return pulled;
    }

    public OrderId id() {
        return id;
    }

    public List<OrderLine> lines() {
        return lines; // already an immutable copy
    }

    public Money total() {
        return total;
    }

    public CorrelationId correlationId() {
        return correlationId;
    }

    public OrderStatus status() {
        return status;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Order other && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Order{id=" + id + ", status=" + status + ", total=" + total + '}';
    }
}
