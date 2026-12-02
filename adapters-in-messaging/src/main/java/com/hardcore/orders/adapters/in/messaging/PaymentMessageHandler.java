package com.hardcore.orders.adapters.in.messaging;

import com.hardcore.orders.application.port.in.ProcessPayment;
import com.hardcore.orders.application.port.out.InboxStore;
import com.hardcore.orders.domain.OrderId;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * The transactional unit of consuming an {@code OrderPlaced} event: register the inbox id and
 * process payment, atomically. On failure the whole thing rolls back (inbox included) so the message
 * can be retried. The listener wraps this and decides where a failed message goes.
 */
@Component
class PaymentMessageHandler {

    private final InboxStore inbox;
    private final ProcessPayment processPayment;

    PaymentMessageHandler(InboxStore inbox, ProcessPayment processPayment) {
        this.inbox = inbox;
        this.processPayment = processPayment;
    }

    @Transactional
    public void handle(UUID eventId, String eventType, OrderId orderId) {
        if (!inbox.registerIfNew(eventId, eventType)) {
            return; // duplicate — already processed
        }
        processPayment.processPaymentFor(orderId);
    }
}
