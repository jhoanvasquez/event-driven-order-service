package com.hardcore.orders.application.service;

/**
 * Signals a transient failure while processing (e.g. the gateway is momentarily unavailable). Thrown
 * so the messaging layer retries the message and, if it keeps failing, routes it to the DLQ. A
 * business decline is <strong>not</strong> transient — that is a normal {@code PaymentRejected}
 * outcome, not this exception.
 */
public class TransientProcessingException extends RuntimeException {

    public TransientProcessingException(String message) {
        super(message);
    }
}
