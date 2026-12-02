package com.hardcore.orders.adapters.out.messaging;

import com.hardcore.orders.application.messaging.EventChannels;
import com.hardcore.orders.application.port.out.DeadLetterChannel;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Adapter over the dead-letter queue. Reports its depth and replays parked messages back onto the
 * orders exchange, stripping the retry/failure headers so each message starts its retries afresh.
 */
@Component
class DeadLetterChannelAdapter implements DeadLetterChannel {

    private static final Logger log = LoggerFactory.getLogger(DeadLetterChannelAdapter.class);

    private final RabbitTemplate rabbitTemplate;
    private final RabbitAdmin rabbitAdmin;

    DeadLetterChannelAdapter(RabbitTemplate rabbitTemplate, RabbitAdmin rabbitAdmin) {
        this.rabbitTemplate = rabbitTemplate;
        this.rabbitAdmin = rabbitAdmin;
    }

    @Override
    public long depth() {
        try {
            QueueInformation info = rabbitAdmin.getQueueInfo(EventChannels.PAYMENT_REQUESTED_DLQ);
            return info == null ? 0 : info.getMessageCount();
        } catch (RuntimeException e) {
            return 0; // broker unavailable — report zero rather than fail a metrics scrape
        }
    }

    @Override
    public List<String> replay(int maxMessages) {
        List<String> replayed = new ArrayList<>();
        for (int i = 0; i < maxMessages; i++) {
            Message message = rabbitTemplate.receive(EventChannels.PAYMENT_REQUESTED_DLQ);
            if (message == null) {
                break; // DLQ empty
            }
            MessageProperties source = message.getMessageProperties();
            String eventType = (String) source.getHeader("eventType");
            String eventId = (String) source.getHeader("eventId");

            rabbitTemplate.send(
                    EventChannels.EXCHANGE, eventType, new Message(message.getBody(), freshProperties(source)));
            replayed.add(eventId);
            log.info("replayed dead letter {} back to {}", eventId, eventType);
        }
        return replayed;
    }

    /** Copy the envelope headers but drop the retry/failure bookkeeping, so attempts reset to zero. */
    private static MessageProperties freshProperties(MessageProperties source) {
        MessageProperties props = new MessageProperties();
        source.getHeaders()
                .forEach(
                        (key, value) -> {
                            if (!EventChannels.ATTEMPT_HEADER.equals(key)
                                    && !key.startsWith("x-death")
                                    && !"x-failure-reason".equals(key)
                                    && !"x-failed-at".equals(key)) {
                                props.setHeader(key, value);
                            }
                        });
        props.setContentType(source.getContentType());
        props.setMessageId(source.getMessageId());
        return props;
    }
}
