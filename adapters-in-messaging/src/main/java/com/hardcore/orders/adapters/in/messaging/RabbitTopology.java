package com.hardcore.orders.adapters.in.messaging;

import com.hardcore.orders.application.messaging.EventChannels;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecoverer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology as code: the orders exchange, the payment-requested quorum queue and its
 * binding, plus a dead-letter exchange and parking-lot queue. Declared as beans so Spring's
 * {@code RabbitAdmin} creates them at startup.
 *
 * <p>Listener-level retry (configured in properties) retries a failing message a few times with
 * backoff; when retries are exhausted, {@link #paymentDlqRecoverer} republishes it to the DLQ. The
 * non-blocking tiered TTL retry queues and the x-death attempt counter are a later refinement.
 */
@Configuration
class RabbitTopology {

    @Bean
    TopicExchange ordersExchange() {
        return new TopicExchange(EventChannels.EXCHANGE, true, false);
    }

    @Bean
    Queue paymentRequestedQueue() {
        return QueueBuilder.durable(EventChannels.PAYMENT_REQUESTED_QUEUE).quorum().build();
    }

    @Bean
    Binding paymentRequestedBinding(Queue paymentRequestedQueue, TopicExchange ordersExchange) {
        return BindingBuilder.bind(paymentRequestedQueue)
                .to(ordersExchange)
                .with(EventChannels.ORDER_PLACED_V1);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(EventChannels.DLX, true, false);
    }

    @Bean
    Queue paymentRequestedDlq() {
        return QueueBuilder.durable(EventChannels.PAYMENT_REQUESTED_DLQ).quorum().build();
    }

    @Bean
    Binding dlqBinding(Queue paymentRequestedDlq, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(paymentRequestedDlq)
                .to(deadLetterExchange)
                .with(EventChannels.PAYMENT_REQUESTED_DLQ);
    }

    /** After listener retries are exhausted, republish the message to the DLQ with failure context. */
    @Bean
    MessageRecoverer paymentDlqRecoverer(RabbitTemplate rabbitTemplate) {
        return new RepublishMessageRecoverer(
                rabbitTemplate, EventChannels.DLX, EventChannels.PAYMENT_REQUESTED_DLQ);
    }
}
