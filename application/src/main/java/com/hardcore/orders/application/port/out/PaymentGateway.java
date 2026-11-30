package com.hardcore.orders.application.port.out;

import com.hardcore.orders.domain.payment.PaymentResult;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Outbound (driven) port for capturing payment through the external gateway. The adapter wraps the
 * call with timeout, retry and a circuit breaker, and translates the gateway's model and errors into
 * a domain {@link PaymentResult} (an anti-corruption layer) — gateway types never leak inward.
 */
public interface PaymentGateway {

    PaymentResult authorize(PaymentInstruction instruction);

    /** What to charge, in primitive form. */
    record PaymentInstruction(String orderId, BigDecimal amount, String currency) {
        public PaymentInstruction {
            Objects.requireNonNull(orderId, "orderId must not be null");
            Objects.requireNonNull(amount, "amount must not be null");
            Objects.requireNonNull(currency, "currency must not be null");
        }
    }
}
