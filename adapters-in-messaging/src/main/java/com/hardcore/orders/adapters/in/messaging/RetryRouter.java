package com.hardcore.orders.adapters.in.messaging;

import com.hardcore.orders.application.messaging.EventChannels;
import java.time.Instant;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Routes a failed message to the right place, tracking retries with an {@code x-attempt} header
 * (our own counter, not {@code x-death}, so an open circuit can retry without counting):
 *
 * <ul>
 *   <li>transient failure → the next delay tier, incrementing {@code x-attempt}; past the last tier → DLQ;
 *   <li>dependency unavailable (circuit open) → the first tier, <strong>without</strong> incrementing;
 *   <li>permanent / unexpected failure → straight to the DLQ.
 * </ul>
 */
@Component
class RetryRouter {

    static final String ATTEMPT_HEADER = EventChannels.ATTEMPT_HEADER;

    private final RabbitTemplate rabbitTemplate;
    private final RetryTiers tiers;

    RetryRouter(RabbitTemplate rabbitTemplate, RetryTiers tiers) {
        this.rabbitTemplate = rabbitTemplate;
        this.tiers = tiers;
    }

    /** Transient failure: move to the next tier; if retries are exhausted, dead-letter. */
    void scheduleRetry(Message original, int attempt) {
        if (attempt >= tiers.maxAttempts()) {
            deadLetter(original, attempt, "retries exhausted");
            return;
        }
        republishToTier(original, attempt, attempt + 1);
    }

    /** Dependency unavailable: retry soon at the first tier without burning an attempt. */
    void scheduleRetryWithoutBurning(Message original, int attempt) {
        republishToTier(original, 0, attempt);
    }

    void deadLetter(Message original, int attempt, String reason) {
        MessageProperties props = copyProperties(original, attempt);
        props.setHeader("x-failure-reason", reason);
        props.setHeader("x-failed-at", Instant.now().toString());
        rabbitTemplate.send(EventChannels.DLX, "", new Message(original.getBody(), props));
    }

    private void republishToTier(Message original, int tierIndex, int newAttempt) {
        MessageProperties props = copyProperties(original, newAttempt);
        // Default exchange routes by queue name straight to the tier queue.
        rabbitTemplate.send("", EventChannels.retryTierQueue(tierIndex), new Message(original.getBody(), props));
    }

    private static MessageProperties copyProperties(Message original, int attempt) {
        MessageProperties source = original.getMessageProperties();
        MessageProperties props = new MessageProperties();
        source.getHeaders().forEach(props::setHeader);
        props.setHeader(ATTEMPT_HEADER, attempt);
        props.setContentType(source.getContentType());
        props.setMessageId(source.getMessageId());
        return props;
    }
}
