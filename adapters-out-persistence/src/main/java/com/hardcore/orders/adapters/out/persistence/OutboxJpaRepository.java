package com.hardcore.orders.adapters.out.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository over the outbox. Internal to the persistence adapter. */
interface OutboxJpaRepository extends JpaRepository<OutboxEventEntity, UUID> {

    List<OutboxEventEntity> findByStatusOrderByOccurredAtAsc(String status, Limit limit);

    long countByStatus(String status);
}
