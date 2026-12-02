package com.hardcore.orders.application.service;

/**
 * Signals that the payment gateway is currently unavailable (its circuit breaker is open), as
 * opposed to an individual request failing. The messaging layer should retry the message
 * <strong>without</strong> counting an attempt: a dependency being down must not push an otherwise
 * healthy message toward the DLQ.
 */
public class PaymentGatewayUnavailableException extends RuntimeException {

    public PaymentGatewayUnavailableException(String message) {
        super(message);
    }
}
