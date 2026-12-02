package com.hardcore.orders.adapters.in.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.hardcore.orders.application.messaging.EventChannels;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class RetryRouterTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final RetryTiers tiers = new RetryTiers(new long[] {5000, 30000, 300000});
    private final RetryRouter router = new RetryRouter(rabbit, tiers);

    private static Message message() {
        MessageProperties props = new MessageProperties();
        props.setHeader("eventId", "e-1");
        return new Message("{}".getBytes(), props);
    }

    private Message captureSend(String expectedExchange, String expectedRoutingKey) {
        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(rabbit).send(eq(expectedExchange), eq(expectedRoutingKey), captor.capture());
        return captor.getValue();
    }

    @Test
    void transient_failure_moves_to_the_next_tier_and_increments_the_attempt() {
        router.scheduleRetry(message(), 0);

        Message sent = captureSend("", EventChannels.retryTierQueue(0));
        assertThat((Integer) sent.getMessageProperties().getHeader(RetryRouter.ATTEMPT_HEADER)).isEqualTo(1);
    }

    @Test
    void later_tiers_are_selected_by_the_current_attempt() {
        router.scheduleRetry(message(), 2);

        Message sent = captureSend("", EventChannels.retryTierQueue(2));
        assertThat((Integer) sent.getMessageProperties().getHeader(RetryRouter.ATTEMPT_HEADER)).isEqualTo(3);
    }

    @Test
    void an_exhausted_message_is_dead_lettered() {
        router.scheduleRetry(message(), 3); // == maxAttempts

        Message sent = captureSend(EventChannels.DLX, "");
        assertThat((String) sent.getMessageProperties().getHeader("x-failure-reason")).isEqualTo("retries exhausted");
    }

    @Test
    void an_open_circuit_retries_without_burning_an_attempt() {
        router.scheduleRetryWithoutBurning(message(), 2);

        Message sent = captureSend("", EventChannels.retryTierQueue(0));
        // attempt is preserved, not incremented
        assertThat((Integer) sent.getMessageProperties().getHeader(RetryRouter.ATTEMPT_HEADER)).isEqualTo(2);
    }

    @Test
    void a_permanent_failure_goes_straight_to_the_dlq() {
        router.deadLetter(message(), 0, "malformed");

        Message sent = captureSend(EventChannels.DLX, "");
        assertThat((String) sent.getMessageProperties().getHeader("x-failure-reason")).isEqualTo("malformed");
    }
}
