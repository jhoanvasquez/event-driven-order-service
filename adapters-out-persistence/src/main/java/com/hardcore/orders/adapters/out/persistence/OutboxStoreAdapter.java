package com.hardcore.orders.adapters.out.persistence;

import com.hardcore.orders.application.port.out.OutboxStore;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Persistence adapter for the {@link OutboxStore} port the relay drains. */
@Repository
class OutboxStoreAdapter implements OutboxStore {

    private final OutboxJpaRepository outbox;

    OutboxStoreAdapter(OutboxJpaRepository outbox) {
        this.outbox = outbox;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoredEvent> fetchPending(int limit) {
        return outbox.findByStatusOrderByOccurredAtAsc("PENDING", Limit.of(limit)).stream()
                .map(OutboxStoreAdapter::toStoredEvent)
                .toList();
    }

    @Override
    @Transactional
    public void markPublished(UUID eventId) {
        outbox.findById(eventId).ifPresent(e -> e.markSent(Instant.now()));
    }

    @Override
    @Transactional(readOnly = true)
    public long countPending() {
        return outbox.countByStatus("PENDING");
    }

    private static StoredEvent toStoredEvent(OutboxEventEntity e) {
        return new StoredEvent(
                e.getEventId(),
                e.getEventType(),
                e.getOccurredAt(),
                e.getAggregateType(),
                e.getAggregateId(),
                e.getCorrelationId(),
                e.getCausationId(),
                e.getSchemaVersion(),
                e.getPayload());
    }
}
