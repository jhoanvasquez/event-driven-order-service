package com.hardcore.orders.adapters.in.messaging;

import com.hardcore.orders.application.messaging.EventChannels;
import com.hardcore.orders.application.port.in.ProcessPayment;
import com.hardcore.orders.application.port.out.InboxStore;
import com.hardcore.orders.domain.OrderId;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The payment consumer. Receives {@code OrderPlaced} events, dedupes via the inbox, and processes
 * payment. Inbox registration and payment processing share one transaction: on success both commit
 * and the message is acked; on a transient failure both roll back and the message is retried and,
 * once retries are exhausted, dead-lettered.
 */
@Component
class OrderPlacedListener {

    private static final Logger log = LoggerFactory.getLogger(OrderPlacedListener.class);

    private final InboxStore inbox;
    private final ProcessPayment processPayment;

    OrderPlacedListener(InboxStore inbox, ProcessPayment processPayment) {
        this.inbox = inbox;
        this.processPayment = processPayment;
    }

    @RabbitListener(queues = EventChannels.PAYMENT_REQUESTED_QUEUE)
    @Transactional
    public void onOrderPlaced(
            @Header("eventId") String eventId,
            @Header("eventType") String eventType,
            @Header("aggregateId") String aggregateId) {

        UUID id = UUID.fromString(eventId);
        if (!inbox.registerIfNew(id, eventType)) {
            log.debug("duplicate event {} ignored", eventId);
            return;
        }

        processPayment.processPaymentFor(new OrderId(UUID.fromString(aggregateId)));
        log.info("processed payment for order {} (event {})", aggregateId, eventId);
    }
}
