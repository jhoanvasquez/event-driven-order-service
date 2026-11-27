package com.hardcore.orders.domain.payment;

import com.hardcore.orders.domain.TransactionId;
import java.util.Objects;

/**
 * The outcome of asking the payment gateway to capture payment, modelled as a sealed result
 * instead of exceptions for the expected business cases.
 *
 * <ul>
 *   <li>{@link Approved} — captured; carries the gateway transaction id.
 *   <li>{@link Declined} — a business rejection (e.g. card declined). Not retried.
 *   <li>{@link RetryableFailure} — a transient fault (timeout, 5xx, reset). Retried, then tiered.
 * </ul>
 *
 * <p>Being sealed, a {@code switch} over the three cases is exhaustive at compile time.
 */
public sealed interface PaymentResult permits PaymentResult.Approved, PaymentResult.Declined, PaymentResult.RetryableFailure {

    record Approved(TransactionId transactionId) implements PaymentResult {
        public Approved {
            Objects.requireNonNull(transactionId, "transactionId must not be null");
        }
    }

    record Declined(String reason) implements PaymentResult {
        public Declined {
            Objects.requireNonNull(reason, "reason must not be null");
            if (reason.isBlank()) {
                throw new IllegalArgumentException("reason must not be blank");
            }
        }
    }

    record RetryableFailure(String cause) implements PaymentResult {
        public RetryableFailure {
            Objects.requireNonNull(cause, "cause must not be null");
            if (cause.isBlank()) {
                throw new IllegalArgumentException("cause must not be blank");
            }
        }
    }
}
