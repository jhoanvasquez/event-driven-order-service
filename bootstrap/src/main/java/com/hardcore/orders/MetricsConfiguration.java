package com.hardcore.orders;

import com.hardcore.orders.application.port.out.DeadLetterChannel;
import com.hardcore.orders.application.port.out.OutboxStore;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Operational gauges exposed via {@code /actuator/prometheus}:
 *
 * <ul>
 *   <li>{@code orders.outbox.pending} — events waiting in the outbox (publication backlog);
 *   <li>{@code orders.dlq.depth} — messages parked in the DLQ.
 * </ul>
 *
 * Circuit-breaker state and retry metrics come for free from Resilience4j's Micrometer binding.
 */
@Configuration
class MetricsConfiguration {

    @Bean
    MeterBinder outboxBacklogGauge(OutboxStore outboxStore) {
        return registry ->
                Gauge.builder("orders.outbox.pending", outboxStore, OutboxStore::countPending)
                        .description("Events awaiting publication in the outbox")
                        .register(registry);
    }

    @Bean
    MeterBinder dlqDepthGauge(DeadLetterChannel deadLetterChannel) {
        return registry ->
                Gauge.builder("orders.dlq.depth", deadLetterChannel, DeadLetterChannel::depth)
                        .description("Messages parked in the dead-letter queue")
                        .register(registry);
    }
}
