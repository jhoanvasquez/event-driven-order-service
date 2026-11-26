/**
 * Outbound payment adapter (driven).
 *
 * <p>HTTP client for the external payment gateway, wrapped by resilience decorators
 * (timeout, retry, circuit breaker) and an anti-corruption layer. Gateway models and
 * error codes are translated into domain concepts here and never leak inward.
 */
package com.hardcore.orders.adapters.out.payment;
