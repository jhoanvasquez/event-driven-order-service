package com.hardcore.orders.adapters.out.payment.gateway;

/** A permanent gateway failure (4xx, malformed request). Not retryable. */
public class PermanentGatewayException extends RuntimeException {

    public PermanentGatewayException(String message) {
        super(message);
    }
}
