package com.hardcore.orders.adapters.out.persistence;

import com.hardcore.orders.application.port.out.OrderRepository;
import com.hardcore.orders.domain.Order;
import com.hardcore.orders.domain.OrderId;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persistence adapter: implements the {@link OrderRepository} port over Spring Data JPA, mapping to
 * and from the separate persistence model. This is the only place that knows the storage details.
 */
@Repository
class OrderRepositoryAdapter implements OrderRepository {

    private final OrderJpaRepository jpa;
    private final OrderMapper mapper = new OrderMapper();

    OrderRepositoryAdapter(OrderJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional
    public void save(Order order, String idempotencyKey) {
        jpa.save(mapper.toEntity(order, idempotencyKey));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Order> findById(OrderId id) {
        return jpa.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OrderId> findIdByIdempotencyKey(String idempotencyKey) {
        return jpa.findByIdempotencyKey(idempotencyKey).map(entity -> new OrderId(entity.getId()));
    }
}
