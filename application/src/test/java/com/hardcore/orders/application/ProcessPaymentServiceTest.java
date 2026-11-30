package com.hardcore.orders.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hardcore.orders.application.port.out.PaymentGateway;
import com.hardcore.orders.application.service.ProcessPaymentService;
import com.hardcore.orders.application.service.TransientProcessingException;
import com.hardcore.orders.domain.CorrelationId;
import com.hardcore.orders.domain.Money;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import com.hardcore.orders.domain.OrderLine;
import com.hardcore.orders.domain.OrderStatus;
import com.hardcore.orders.domain.Quantity;
import com.hardcore.orders.domain.Sku;
import com.hardcore.orders.domain.TransactionId;
import com.hardcore.orders.domain.payment.PaymentResult;
import com.hardcore.orders.domain.payment.PaymentResult.Approved;
import com.hardcore.orders.domain.payment.PaymentResult.Declined;
import com.hardcore.orders.domain.payment.PaymentResult.RetryableFailure;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProcessPaymentServiceTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC);

    private final InMemoryOrderRepository repository = new InMemoryOrderRepository();

    private OrderId givenPlacedOrder() {
        OrderId id = new OrderId(UUID.randomUUID());
        Order order =
                Order.place(
                        id,
                        List.of(OrderLine.of(Sku.of("SKU-1"), Quantity.of(2), Money.of("10.00", "USD"))),
                        CorrelationId.newId(),
                        CLOCK);
        order.pullDomainEvents();
        repository.save(order, "key-" + id, List.of());
        return id;
    }

    private ProcessPaymentService serviceReturning(PaymentResult result) {
        PaymentGateway gateway = instruction -> result;
        return new ProcessPaymentService(repository, gateway, CLOCK);
    }

    @Test
    void an_approval_marks_the_order_paid() {
        OrderId id = givenPlacedOrder();

        serviceReturning(new Approved(TransactionId.of("tx-1"))).processPaymentFor(id);

        assertThat(repository.findById(id).orElseThrow().status()).isEqualTo(OrderStatus.PAID);
        assertThat(repository.outbox())
                .singleElement()
                .satisfies(e -> assertThat(e.eventType()).isEqualTo("orders.payment-captured.v1"));
    }

    @Test
    void a_decline_marks_the_order_payment_failed() {
        OrderId id = givenPlacedOrder();

        serviceReturning(new Declined("card declined")).processPaymentFor(id);

        assertThat(repository.findById(id).orElseThrow().status())
                .isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(repository.outbox())
                .singleElement()
                .satisfies(e -> assertThat(e.eventType()).isEqualTo("orders.payment-rejected.v1"));
    }

    @Test
    void a_retryable_failure_is_raised_and_nothing_is_persisted() {
        OrderId id = givenPlacedOrder();

        assertThatThrownBy(
                        () -> serviceReturning(new RetryableFailure("gateway down")).processPaymentFor(id))
                .isInstanceOf(TransientProcessingException.class)
                .hasMessageContaining("gateway down");

        // The use case threw before persisting, so no event was written to the outbox. The actual
        // rollback of the in-flight state change is exercised by the DB-backed DLQ integration test;
        // the in-memory fake cannot model transaction rollback.
        assertThat(repository.outbox()).isEmpty();
    }
}
