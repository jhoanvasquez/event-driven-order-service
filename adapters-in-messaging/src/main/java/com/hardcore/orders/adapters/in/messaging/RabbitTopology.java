package com.hardcore.orders.adapters.in.messaging;

import com.hardcore.orders.application.messaging.EventChannels;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology as code: the orders exchange, the payment-requested queue (a durable quorum
 * queue), and the binding on the {@code orders.order-placed.v1} routing key. Declared as beans so
 * Spring's {@code RabbitAdmin} creates them at startup. The retry tiers and DLQ are added in Week 5.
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
}
