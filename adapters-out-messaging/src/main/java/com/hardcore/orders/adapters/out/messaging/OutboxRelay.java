package com.hardcore.orders.adapters.out.messaging;

import com.hardcore.orders.application.messaging.EventChannels;
import com.hardcore.orders.application.port.out.OutboxStore;
import com.hardcore.orders.application.port.out.OutboxStore.StoredEvent;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Drains the transactional outbox to RabbitMQ. Runs on a fixed schedule: it reads a batch of pending
 * events, publishes them to the exchange, waits for <strong>publisher confirms</strong>, and only
 * then marks them published. If a confirm does not arrive the rows stay pending and are retried next
 * tick — at-least-once publication, which idempotent consumers tolerate.
 */
@Component
class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);
    private static final int BATCH_SIZE = 100;
    private static final long CONFIRM_TIMEOUT_MS = 5_000;

    private final OutboxStore outbox;
    private final RabbitTemplate rabbitTemplate;

    OutboxRelay(OutboxStore outbox, RabbitTemplate rabbitTemplate) {
        this.outbox = outbox;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${order-service.outbox.poll-interval-ms:1000}")
    void publishPending() {
        List<StoredEvent> batch = outbox.fetchPending(BATCH_SIZE);
        if (batch.isEmpty()) {
            return;
        }

        Boolean confirmed =
                rabbitTemplate.invoke(
                        operations -> {
                            batch.forEach(event -> send(operations, event));
                            return operations.waitForConfirms(CONFIRM_TIMEOUT_MS);
                        });

        if (Boolean.TRUE.equals(confirmed)) {
            batch.forEach(event -> outbox.markPublished(event.eventId()));
            log.debug("published {} outbox event(s)", batch.size());
        } else {
            log.warn("publisher confirms not received for {} event(s); will retry", batch.size());
        }
    }

    private void send(RabbitOperations operations, StoredEvent event) {
        operations.convertAndSend(
                EventChannels.EXCHANGE,
                event.eventType(),
                event.payloadJson(),
                message -> {
                    var props = message.getMessageProperties();
                    props.setMessageId(event.eventId().toString());
                    props.setContentType("application/json");
                    props.setHeader("eventId", event.eventId().toString());
                    props.setHeader("eventType", event.eventType());
                    props.setHeader("aggregateId", event.aggregateId());
                    props.setHeader("correlationId", event.correlationId().toString());
                    if (event.causationId() != null) {
                        props.setHeader("causationId", event.causationId().toString());
                    }
                    props.setHeader("schemaVersion", event.schemaVersion());
                    props.setHeader("occurredAt", event.occurredAt().toString());
                    return message;
                });
    }
}
