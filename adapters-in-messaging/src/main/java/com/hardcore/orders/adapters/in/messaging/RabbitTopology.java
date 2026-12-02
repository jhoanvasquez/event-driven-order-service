package com.hardcore.orders.adapters.in.messaging;

import com.hardcore.orders.application.messaging.EventChannels;
import java.util.ArrayList;
import java.util.List;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology as code.
 *
 * <pre>
 *   orders.exchange --order-placed.v1--> payment.requested.q (main)
 *
 *   On a transient failure the consumer republishes the message to a delay tier:
 *     payment.retry.{i}.q  (TTL per tier) --expire--> payment.requeue.ex --> payment.requested.q
 *   After the last tier, or on a permanent failure, it goes to:
 *     payment.dlx (fanout) --> payment.requested.dlq (parking lot)
 * </pre>
 *
 * The main queue also dead-letters to the DLX as a safety net for hard, unexpected failures.
 */
@Configuration
class RabbitTopology {

    @Bean
    TopicExchange ordersExchange() {
        return new TopicExchange(EventChannels.EXCHANGE, true, false);
    }

    @Bean
    FanoutExchange deadLetterExchange() {
        return new FanoutExchange(EventChannels.DLX, true, false);
    }

    @Bean
    FanoutExchange requeueExchange() {
        return new FanoutExchange(EventChannels.REQUEUE_EXCHANGE, true, false);
    }

    @Bean
    Queue paymentRequestedQueue() {
        return QueueBuilder.durable(EventChannels.PAYMENT_REQUESTED_QUEUE)
                .quorum()
                .deadLetterExchange(EventChannels.DLX) // safety net for hard nacks
                .build();
    }

    @Bean
    Queue paymentRequestedDlq() {
        return QueueBuilder.durable(EventChannels.PAYMENT_REQUESTED_DLQ).quorum().build();
    }

    @Bean
    Binding paymentRequestedBinding(Queue paymentRequestedQueue, TopicExchange ordersExchange) {
        return BindingBuilder.bind(paymentRequestedQueue)
                .to(ordersExchange)
                .with(EventChannels.ORDER_PLACED_V1);
    }

    @Bean
    Binding dlqBinding(Queue paymentRequestedDlq, FanoutExchange deadLetterExchange) {
        return BindingBuilder.bind(paymentRequestedDlq).to(deadLetterExchange);
    }

    @Bean
    Binding requeueBinding(Queue paymentRequestedQueue, FanoutExchange requeueExchange) {
        return BindingBuilder.bind(paymentRequestedQueue).to(requeueExchange);
    }

    /** One delay-tier queue per configured TTL; each dead-letters back to the main queue on expiry. */
    @Bean
    Declarables retryTierQueues(RetryTiers tiers) {
        List<Declarable> declarables = new ArrayList<>();
        for (int i = 0; i < tiers.count(); i++) {
            declarables.add(
                    QueueBuilder.durable(EventChannels.retryTierQueue(i))
                            .ttl((int) tiers.delayMs(i))
                            .deadLetterExchange(EventChannels.REQUEUE_EXCHANGE)
                            .build());
        }
        return new Declarables(declarables);
    }
}
