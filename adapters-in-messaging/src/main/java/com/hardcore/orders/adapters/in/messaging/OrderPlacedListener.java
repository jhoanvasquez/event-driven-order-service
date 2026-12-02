package com.hardcore.orders.adapters.in.messaging;

import com.hardcore.orders.application.messaging.EventChannels;
import com.hardcore.orders.application.service.PaymentGatewayUnavailableException;
import com.hardcore.orders.application.service.TransientProcessingException;
import com.hardcore.orders.domain.OrderId;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

/**
 * The payment consumer. Processes an {@code OrderPlaced} event in a transaction and, if it fails,
 * routes the message itself: transient failures go to the delay tiers (then the DLQ), a circuit-open
 * dependency retries without burning an attempt, and permanent failures go straight to the DLQ. On
 * return the container acknowledges the original — the failed copy now lives in a retry tier or DLQ.
 */
@Component
class OrderPlacedListener {

    private static final Logger log = LoggerFactory.getLogger(OrderPlacedListener.class);

    private final PaymentMessageHandler handler;
    private final RetryRouter retryRouter;

    OrderPlacedListener(PaymentMessageHandler handler, RetryRouter retryRouter) {
        this.handler = handler;
        this.retryRouter = retryRouter;
    }

    @RabbitListener(queues = EventChannels.PAYMENT_REQUESTED_QUEUE)
    public void onOrderPlaced(
            Message message,
            @Header("eventId") String eventId,
            @Header("eventType") String eventType,
            @Header("aggregateId") String aggregateId,
            @Header(name = RetryRouter.ATTEMPT_HEADER, required = false) Integer attemptHeader) {

        int attempt = attemptHeader == null ? 0 : attemptHeader;
        try {
            handler.handle(
                    UUID.fromString(eventId), eventType, new OrderId(UUID.fromString(aggregateId)));
        } catch (PaymentGatewayUnavailableException e) {
            log.warn("gateway unavailable; retrying event {} without burning attempt {}", eventId, attempt);
            retryRouter.scheduleRetryWithoutBurning(message, attempt);
        } catch (TransientProcessingException e) {
            log.warn("transient failure for event {} at attempt {}: {}", eventId, attempt, e.getMessage());
            retryRouter.scheduleRetry(message, attempt);
        } catch (RuntimeException e) {
            log.error("permanent failure for event {}; dead-lettering: {}", eventId, e.toString());
            retryRouter.deadLetter(message, attempt, e.toString());
        }
    }
}
