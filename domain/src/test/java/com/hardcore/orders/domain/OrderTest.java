package com.hardcore.orders.domain;

import static com.hardcore.orders.domain.Fixtures.FIXED_CLOCK;
import static com.hardcore.orders.domain.Fixtures.line;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hardcore.orders.domain.event.OrderCancelled;
import com.hardcore.orders.domain.event.OrderEvent;
import com.hardcore.orders.domain.event.OrderPlaced;
import com.hardcore.orders.domain.event.PaymentCaptured;
import com.hardcore.orders.domain.event.PaymentRejected;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class OrderTest {

    private static OrderId anId() {
        return new OrderId(UUID.randomUUID());
    }

    @Nested
    class Placing {

        @Test
        void places_an_order_in_PLACED_with_the_summed_total() {
            Order order =
                    Order.place(
                            anId(),
                            List.of(line("SKU-1", 2, "10.00"), line("SKU-2", 1, "5.50")),
                            CorrelationId.newId(),
                            FIXED_CLOCK);

            assertThat(order.status()).isEqualTo(OrderStatus.PLACED);
            assertThat(order.total()).isEqualTo(Money.of("25.50", "USD"));
            assertThat(order.lines()).hasSize(2);
        }

        @Test
        void records_an_OrderPlaced_event_with_the_total_and_correlation() {
            CorrelationId correlationId = CorrelationId.newId();
            OrderId id = anId();

            Order order = Order.place(id, List.of(line("SKU-1", 1, "10.00")), correlationId, FIXED_CLOCK);

            List<OrderEvent> events = order.pullDomainEvents();
            assertThat(events).hasSize(1);
            assertThat(events.get(0)).isInstanceOf(OrderPlaced.class);
            OrderPlaced placed = (OrderPlaced) events.get(0);
            assertThat(placed.orderId()).isEqualTo(id);
            assertThat(placed.total()).isEqualTo(Money.of("10.00", "USD"));
            assertThat(placed.correlationId()).isEqualTo(correlationId);
            assertThat(placed.occurredAt()).isEqualTo(FIXED_CLOCK.instant());
        }

        @Test
        void rejects_an_order_with_no_lines() {
            assertThatThrownBy(
                            () -> Order.place(anId(), List.of(), CorrelationId.newId(), FIXED_CLOCK))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("at least one line");
        }

        @Test
        void rejects_lines_that_mix_currencies() {
            OrderLine usd = line("SKU-1", 1, "10.00");
            OrderLine eur = OrderLine.of(Sku.of("SKU-2"), Quantity.of(1), Money.of("10.00", "EUR"));

            assertThatThrownBy(
                            () -> Order.place(anId(), List.of(usd, eur), CorrelationId.newId(), FIXED_CLOCK))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("currency mismatch");
        }

        @Test
        void the_lines_view_is_immutable() {
            Order order = Fixtures.placedOrder();
            assertThatThrownBy(() -> order.lines().clear())
                    .isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void pulling_events_clears_them() {
            Order order = Fixtures.placedOrder();
            assertThat(order.pullDomainEvents()).hasSize(1);
            assertThat(order.pullDomainEvents()).isEmpty();
        }
    }

    @Nested
    class HappyPath {

        @Test
        void placed_to_pending_to_paid_to_confirmed() {
            Order order = Fixtures.placedOrder();
            order.pullDomainEvents();

            order.markPaymentPending();
            assertThat(order.status()).isEqualTo(OrderStatus.PAYMENT_PENDING);

            order.markPaid(TransactionId.of("tx-1"), FIXED_CLOCK);
            assertThat(order.status()).isEqualTo(OrderStatus.PAID);

            List<OrderEvent> events = order.pullDomainEvents();
            assertThat(events).singleElement().isInstanceOf(PaymentCaptured.class);
            PaymentCaptured captured = (PaymentCaptured) events.get(0);
            assertThat(captured.transactionId()).isEqualTo(TransactionId.of("tx-1"));
            assertThat(captured.amount()).isEqualTo(order.total());

            order.confirm();
            assertThat(order.status()).isEqualTo(OrderStatus.CONFIRMED);
        }
    }

    @Nested
    class FailureBranches {

        @Test
        void a_pending_order_can_be_rejected() {
            Order order = Fixtures.pendingOrder();

            order.markPaymentFailed("card declined", FIXED_CLOCK);

            assertThat(order.status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
            PaymentRejected rejected = (PaymentRejected) order.pullDomainEvents().get(0);
            assertThat(rejected.reason()).isEqualTo("card declined");
        }

        @Test
        void a_placed_order_can_be_cancelled() {
            Order order = Fixtures.placedOrder();
            order.pullDomainEvents();

            order.cancel(FIXED_CLOCK);

            assertThat(order.status()).isEqualTo(OrderStatus.CANCELLED);
            assertThat(order.pullDomainEvents()).singleElement().isInstanceOf(OrderCancelled.class);
        }
    }

    @Nested
    class IllegalTransitions {

        @Test
        void cannot_pay_an_order_that_is_not_pending() {
            Order order = Fixtures.placedOrder(); // still PLACED

            assertThatThrownBy(() -> order.markPaid(TransactionId.of("tx-1"), FIXED_CLOCK))
                    .isInstanceOf(IllegalOrderTransitionException.class);
        }

        @Test
        void cannot_confirm_an_unpaid_order() {
            Order order = Fixtures.placedOrder();

            assertThatThrownBy(order::confirm).isInstanceOf(IllegalOrderTransitionException.class);
        }

        @Test
        void cannot_cancel_a_paid_order() {
            Order order = Fixtures.pendingOrder();
            order.markPaid(TransactionId.of("tx-1"), FIXED_CLOCK);

            assertThatThrownBy(() -> order.cancel(FIXED_CLOCK))
                    .isInstanceOf(IllegalOrderTransitionException.class)
                    .satisfies(
                            ex -> {
                                IllegalOrderTransitionException e = (IllegalOrderTransitionException) ex;
                                assertThat(e.from()).isEqualTo(OrderStatus.PAID);
                                assertThat(e.to()).isEqualTo(OrderStatus.CANCELLED);
                            });
        }
    }

    @Test
    void toString_summarises_id_status_and_total() {
        Order order = Fixtures.placedOrder();
        assertThat(order.toString())
                .contains(order.id().toString())
                .contains("PLACED")
                .contains("25.50 USD");
    }

    @Test
    void identity_is_by_id() {
        OrderId id = anId();
        Order a = Order.place(id, List.of(line("SKU-1", 1, "1.00")), CorrelationId.newId(), FIXED_CLOCK);
        Order b = Order.place(id, List.of(line("SKU-9", 9, "9.00")), CorrelationId.newId(), FIXED_CLOCK);

        assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
    }
}
