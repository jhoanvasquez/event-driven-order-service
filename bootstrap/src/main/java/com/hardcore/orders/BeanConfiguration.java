package com.hardcore.orders;

import com.hardcore.orders.application.port.in.GetOrder;
import com.hardcore.orders.application.port.in.PlaceOrder;
import com.hardcore.orders.application.port.in.ProcessPayment;
import com.hardcore.orders.application.port.in.ReplayDeadLetters;
import com.hardcore.orders.application.port.out.DeadLetterChannel;
import com.hardcore.orders.application.port.out.IdGenerator;
import com.hardcore.orders.application.port.out.OrderRepository;
import com.hardcore.orders.application.port.out.PaymentGateway;
import com.hardcore.orders.application.port.out.ReplayAudit;
import com.hardcore.orders.application.service.GetOrderService;
import com.hardcore.orders.application.service.PlaceOrderService;
import com.hardcore.orders.application.service.ProcessPaymentService;
import com.hardcore.orders.application.service.ReplayDeadLettersService;
import com.hardcore.orders.domain.OrderId;
import java.time.Clock;
import java.util.UUID;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Composition root: wires the framework-free application services to their ports. The repository
 * port is provided by the persistence adapter (a scanned component); everything else is assembled
 * here so the application and domain modules never see Spring. Scheduling is enabled so the outbox
 * relay runs.
 */
@Configuration
@EnableScheduling
class BeanConfiguration {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * The DLQ channel needs a {@link RabbitAdmin} to read queue depth. Declared explicitly so it is
     * always present; skipped if Spring Boot already contributes an admin.
     */
    @Bean
    @ConditionalOnMissingBean(AmqpAdmin.class)
    RabbitAdmin rabbitAdmin(ConnectionFactory connectionFactory) {
        return new RabbitAdmin(connectionFactory);
    }

    @Bean
    IdGenerator idGenerator() {
        return () -> new OrderId(UUID.randomUUID());
    }

    @Bean
    PlaceOrder placeOrder(OrderRepository orders, IdGenerator idGenerator, Clock clock) {
        return new PlaceOrderService(orders, idGenerator, clock);
    }

    @Bean
    GetOrder getOrder(OrderRepository orders) {
        return new GetOrderService(orders);
    }

    @Bean
    ProcessPayment processPayment(OrderRepository orders, PaymentGateway paymentGateway, Clock clock) {
        return new ProcessPaymentService(orders, paymentGateway, clock);
    }

    @Bean
    ReplayDeadLetters replayDeadLetters(
            DeadLetterChannel deadLetters, ReplayAudit audit, Clock clock) {
        return new ReplayDeadLettersService(deadLetters, audit, clock);
    }
}
