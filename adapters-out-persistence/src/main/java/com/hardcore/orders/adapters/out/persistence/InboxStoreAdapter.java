package com.hardcore.orders.adapters.out.persistence;

import com.hardcore.orders.application.port.out.InboxStore;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Persistence adapter for the {@link InboxStore} port that makes consumers idempotent. */
@Repository
class InboxStoreAdapter implements InboxStore {

    private final InboxJpaRepository inbox;

    InboxStoreAdapter(InboxJpaRepository inbox) {
        this.inbox = inbox;
    }

    @Override
    @Transactional
    public boolean registerIfNew(UUID eventId, String eventType) {
        if (inbox.existsById(eventId)) {
            return false;
        }
        inbox.save(new InboxEventEntity(eventId, eventType, Instant.now()));
        return true;
    }
}
