package com.hardcore.orders.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OrderStatusTest {

    @Test
    void placed_can_go_to_payment_pending_or_cancelled_only() {
        assertThat(OrderStatus.PLACED.canTransitionTo(OrderStatus.PAYMENT_PENDING)).isTrue();
        assertThat(OrderStatus.PLACED.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
        assertThat(OrderStatus.PLACED.canTransitionTo(OrderStatus.PAID)).isFalse();
        assertThat(OrderStatus.PLACED.canTransitionTo(OrderStatus.CONFIRMED)).isFalse();
    }

    @Test
    void payment_pending_can_resolve_to_paid_failed_or_cancelled() {
        assertThat(OrderStatus.PAYMENT_PENDING.canTransitionTo(OrderStatus.PAID)).isTrue();
        assertThat(OrderStatus.PAYMENT_PENDING.canTransitionTo(OrderStatus.PAYMENT_FAILED)).isTrue();
        assertThat(OrderStatus.PAYMENT_PENDING.canTransitionTo(OrderStatus.CANCELLED)).isTrue();
        assertThat(OrderStatus.PAYMENT_PENDING.canTransitionTo(OrderStatus.CONFIRMED)).isFalse();
    }

    @Test
    void paid_can_only_be_confirmed() {
        assertThat(OrderStatus.PAID.canTransitionTo(OrderStatus.CONFIRMED)).isTrue();
        assertThat(OrderStatus.PAID.canTransitionTo(OrderStatus.CANCELLED)).isFalse();
    }

    @Test
    void terminal_states_allow_no_transitions() {
        assertThat(OrderStatus.CONFIRMED.isTerminal()).isTrue();
        assertThat(OrderStatus.PAYMENT_FAILED.isTerminal()).isTrue();
        assertThat(OrderStatus.CANCELLED.isTerminal()).isTrue();

        assertThat(OrderStatus.PLACED.isTerminal()).isFalse();
        assertThat(OrderStatus.PAYMENT_PENDING.isTerminal()).isFalse();
        assertThat(OrderStatus.PAID.isTerminal()).isFalse();
    }
}
