package com.hardcore.orders.application.messaging;

/**
 * The public messaging contract: exchange, routing keys (versioned event types), and the consumer
 * queue. Lives in the application layer so both messaging adapters reference the same constants
 * without depending on each other.
 */
public final class EventChannels {

    private EventChannels() {}

    /** Topic exchange all order integration events are published to. */
    public static final String EXCHANGE = "orders.exchange";

    /** Versioned routing key / event type for {@code OrderPlaced}. */
    public static final String ORDER_PLACED_V1 = "orders.order-placed.v1";

    public static final String PAYMENT_CAPTURED_V1 = "orders.payment-captured.v1";
    public static final String PAYMENT_REJECTED_V1 = "orders.payment-rejected.v1";
    public static final String ORDER_CANCELLED_V1 = "orders.order-cancelled.v1";

    /** Queue the payment consumer binds to {@link #ORDER_PLACED_V1}. */
    public static final String PAYMENT_REQUESTED_QUEUE = "payment.requested.q";

    /** Dead-letter exchange and parking-lot queue for messages that exhausted their retries. */
    public static final String DLX = "payment.dlx";
    public static final String PAYMENT_REQUESTED_DLQ = "payment.requested.dlq";

    /** Fanout exchange the delay tiers dead-letter to on TTL expiry; routes back to the main queue. */
    public static final String REQUEUE_EXCHANGE = "payment.requeue.ex";

    /** Header carrying the consumer's own retry attempt counter. */
    public static final String ATTEMPT_HEADER = "x-attempt";

    /** Name of the delay-tier queue for a given tier index (0-based). Each tier has its own TTL. */
    public static String retryTierQueue(int tierIndex) {
        return "payment.retry." + tierIndex + ".q";
    }
}
