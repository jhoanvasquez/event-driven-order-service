package com.hardcore.orders.adapters.in.messaging;

import com.hardcore.orders.application.messaging.EventChannels;
import com.hardcore.orders.application.port.out.InboxStore;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The payment consumer. Receives {@code OrderPlaced} integration events and is idempotent via the
 * inbox: a duplicate {@code eventId} is recorded once and ignored on redelivery. The transaction
 * commits the inbox record, then the container acknowledges the message.
 *
 * <p>Week 4 records receipt only; the payment-gateway call and the resulting events arrive in Week 5.
 */
@Component
class OrderPlacedListener {

    private static final Logger log = LoggerFactory.getLogger(OrderPlacedListener.class);

    private final InboxStore inbox;

    OrderPlacedListener(InboxStore inbox) {
        this.inbox = inbox;
    }

    @RabbitListener(queues = EventChannels.PAYMENT_REQUESTED_QUEUE)
    @Transactional
    public void onOrderPlaced(
            @Header("eventId") String eventId, @Header("eventType") String eventType) {

        UUID id = UUID.fromString(eventId);
        if (!inbox.registerIfNew(id, eventType)) {
            log.debug("duplicate event {} ignored", eventId);
            return;
        }

        // Week 5 will call the payment gateway here and emit PaymentCaptured / PaymentRejected.
        log.info("received {} ({})", eventType, eventId);
    }
}
