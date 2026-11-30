package com.hardcore.orders.application.service;

import com.hardcore.orders.application.messaging.IntegrationEventMapper;
import com.hardcore.orders.application.port.in.ProcessPayment;
import com.hardcore.orders.application.port.out.IntegrationEvent;
import com.hardcore.orders.application.port.out.OrderRepository;
import com.hardcore.orders.application.port.out.PaymentGateway;
import com.hardcore.orders.application.port.out.PaymentGateway.PaymentInstruction;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import com.hardcore.orders.domain.OrderStatus;
import com.hardcore.orders.domain.payment.PaymentResult;
import com.hardcore.orders.domain.payment.PaymentResult.Approved;
import com.hardcore.orders.domain.payment.PaymentResult.Declined;
import com.hardcore.orders.domain.payment.PaymentResult.RetryableFailure;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Processes payment for a placed order: moves it to PAYMENT_PENDING, asks the gateway to capture
 * payment, and applies the outcome.
 *
 * <ul>
 *   <li>{@code Approved} → the order is marked PAID (emits PaymentCaptured).
 *   <li>{@code Declined} → the order is marked PAYMENT_FAILED (emits PaymentRejected) — a normal
 *       business outcome, acknowledged.
 *   <li>{@code RetryableFailure} → throws {@link TransientProcessingException} so the messaging
 *       layer retries and eventually dead-letters; nothing is persisted and the message is redelivered.
 * </ul>
 *
 * The state change and its events are persisted atomically (transactional outbox).
 */
public final class ProcessPaymentService implements ProcessPayment {

    private final OrderRepository orders;
    private final PaymentGateway paymentGateway;
    private final Clock clock;

    public ProcessPaymentService(OrderRepository orders, PaymentGateway paymentGateway, Clock clock) {
        this.orders = Objects.requireNonNull(orders);
        this.paymentGateway = Objects.requireNonNull(paymentGateway);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public void processPaymentFor(OrderId orderId) {
        Order order =
                orders.findById(orderId)
                        .orElseThrow(() -> new IllegalStateException("order not found: " + orderId));

        if (order.status() == OrderStatus.PLACED) {
            order.markPaymentPending();
        }

        PaymentResult result =
                paymentGateway.authorize(
                        new PaymentInstruction(
                                orderId.toString(),
                                order.total().amount(),
                                order.total().currency().getCurrencyCode()));

        switch (result) {
            case Approved a -> order.markPaid(a.transactionId(), clock);
            case Declined d -> order.markPaymentFailed(d.reason(), clock);
            case RetryableFailure r -> throw new TransientProcessingException(r.cause());
        }

        List<IntegrationEvent> events =
                IntegrationEventMapper.toIntegrationEvents(order.pullDomainEvents());
        orders.update(order, events);
    }
}
