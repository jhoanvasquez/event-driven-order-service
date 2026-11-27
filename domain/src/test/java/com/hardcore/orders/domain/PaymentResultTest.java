package com.hardcore.orders.domain;

import static com.hardcore.orders.domain.Fixtures.FIXED_CLOCK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hardcore.orders.domain.payment.PaymentResult;
import com.hardcore.orders.domain.payment.PaymentResult.Approved;
import com.hardcore.orders.domain.payment.PaymentResult.Declined;
import com.hardcore.orders.domain.payment.PaymentResult.RetryableFailure;
import org.junit.jupiter.api.Test;

/**
 * Demonstrates the sealed {@link PaymentResult} driving order transitions via an exhaustive
 * pattern-matching switch — the compiler guarantees every case is handled. In production this logic
 * lives in the application layer; here it proves the modelling.
 */
class PaymentResultTest {

    /** A transient fault that should be retried, never swallowed as a business outcome. */
    static final class TransientProcessingException extends RuntimeException {
        TransientProcessingException(String cause) {
            super(cause);
        }
    }

    private static void apply(Order order, PaymentResult result) {
        switch (result) {
            case Approved a -> order.markPaid(a.transactionId(), FIXED_CLOCK);
            case Declined d -> order.markPaymentFailed(d.reason(), FIXED_CLOCK);
            case RetryableFailure r -> throw new TransientProcessingException(r.cause());
        }
    }

    @Test
    void approved_marks_the_order_paid() {
        Order order = Fixtures.pendingOrder();

        apply(order, new Approved(TransactionId.of("tx-1")));

        assertThat(order.status()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void declined_marks_the_order_payment_failed() {
        Order order = Fixtures.pendingOrder();

        apply(order, new Declined("card declined"));

        assertThat(order.status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
    }

    @Test
    void retryable_failure_is_raised_for_the_messaging_layer_to_retry() {
        Order order = Fixtures.pendingOrder();

        assertThatThrownBy(() -> apply(order, new RetryableFailure("gateway timeout")))
                .isInstanceOf(TransientProcessingException.class)
                .hasMessageContaining("gateway timeout");
        assertThat(order.status()).isEqualTo(OrderStatus.PAYMENT_PENDING);
    }

    @Test
    void result_cases_validate_their_inputs() {
        assertThatThrownBy(() -> new Declined(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetryableFailure(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Approved(null)).isInstanceOf(NullPointerException.class);
    }
}
