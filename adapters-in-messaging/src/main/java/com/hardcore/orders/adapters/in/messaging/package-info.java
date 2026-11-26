/**
 * Inbound messaging adapter (driving).
 *
 * <p>RabbitMQ listeners, the retry/DLQ topology, and inbox-based idempotency. Listeners
 * translate messages into use-case calls and acknowledge manually only after the
 * transaction commits.
 */
package com.hardcore.orders.adapters.in.messaging;
