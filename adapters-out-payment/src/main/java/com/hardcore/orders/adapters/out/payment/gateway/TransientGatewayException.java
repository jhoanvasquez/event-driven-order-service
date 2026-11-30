package com.hardcore.orders.adapters.out.payment.gateway;

/** A transient gateway failure (timeout, 5xx, connection reset). Retryable. */
public class TransientGatewayException extends RuntimeException {

    public TransientGatewayException(String message) {
        super(message);
    }
}
