package com.hardcore.orders.adapters.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** Persistence model for an inbox row: an event id a consumer has already processed. */
@Entity
@Table(name = "inbox_events")
class InboxEventEntity {

    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected InboxEventEntity() {
        // required by JPA
    }

    InboxEventEntity(UUID eventId, String eventType, Instant receivedAt) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.receivedAt = receivedAt;
    }

    UUID getEventId() {
        return eventId;
    }
}
