package com.hardcore.orders.adapters.out.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hardcore.orders.application.port.out.IntegrationEvent;
import com.hardcore.orders.application.port.out.OrderRepository;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistence adapter: implements the {@link OrderRepository} port over Spring Data JPA, mapping to
 * and from the separate persistence model. {@link #save} writes the order and its integration events
 * to the outbox in one transaction — the transactional outbox.
 */
@Repository
class OrderRepositoryAdapter implements OrderRepository {

    private final OrderJpaRepository orders;
    private final OutboxJpaRepository outbox;
    private final OrderMapper mapper = new OrderMapper();
    private final ObjectMapper objectMapper = new ObjectMapper();

    OrderRepositoryAdapter(OrderJpaRepository orders, OutboxJpaRepository outbox) {
        this.orders = orders;
        this.outbox = outbox;
    }

    @Override
    @Transactional
    public void save(Order order, String idempotencyKey, List<IntegrationEvent> events) {
        orders.save(mapper.toEntity(order, idempotencyKey));
        outbox.saveAll(events.stream().map(this::toOutboxEntity).toList());
    }

    @Override
    @Transactional
    public void update(Order order, List<IntegrationEvent> events) {
        OrderEntity entity =
                orders.findById(order.id().value())
                        .orElseThrow(
                                () -> new IllegalStateException("order not found: " + order.id()));
        entity.setStatus(order.status().name()); // only the lifecycle state changes in the payment flow
        outbox.saveAll(events.stream().map(this::toOutboxEntity).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findById(OrderId id) {
        return orders.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OrderId> findIdByIdempotencyKey(String idempotencyKey) {
        return orders.findByIdempotencyKey(idempotencyKey).map(entity -> new OrderId(entity.getId()));
    }

    private OutboxEventEntity toOutboxEntity(IntegrationEvent event) {
        return OutboxEventEntity.pending(
                event.eventId(),
                event.eventType(),
                event.aggregateType(),
                event.aggregateId(),
                event.correlationId(),
                event.causationId(),
                event.schemaVersion(),
                serialize(event.payload()),
                event.occurredAt());
    }

    private String serialize(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to serialize event payload", e);
        }
    }
}
