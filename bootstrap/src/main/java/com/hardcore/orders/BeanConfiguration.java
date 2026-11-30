package com.hardcore.orders;

import com.hardcore.orders.application.port.in.GetOrder;
import com.hardcore.orders.application.port.in.PlaceOrder;
import com.hardcore.orders.application.port.in.ProcessPayment;
import com.hardcore.orders.application.port.out.IdGenerator;
import com.hardcore.orders.application.port.out.OrderRepository;
import com.hardcore.orders.application.port.out.PaymentGateway;
import com.hardcore.orders.application.service.GetOrderService;
import com.hardcore.orders.application.service.PlaceOrderService;
import com.hardcore.orders.application.service.ProcessPaymentService;
import com.hardcore.orders.domain.OrderId;
import java.time.Clock;
import java.util.UUID;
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
}
