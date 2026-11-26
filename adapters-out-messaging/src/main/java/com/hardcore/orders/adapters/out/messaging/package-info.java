/**
 * Outbound messaging adapter (driven).
 *
 * <p>The outbox relay and the publisher. Maps domain events to versioned integration
 * events and publishes them with publisher confirms, tolerating restarts and duplicate
 * publication.
 */
package com.hardcore.orders.adapters.out.messaging;
