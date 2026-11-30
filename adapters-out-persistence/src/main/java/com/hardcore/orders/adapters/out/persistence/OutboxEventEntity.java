package com.hardcore.orders.adapters.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** Persistence model for a transactional-outbox row. Written in the same transaction as the order. */
@Entity
@Table(name = "outbox_events")
class OutboxEventEntity {

    @Id
    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @Column(name = "aggregate_type", nullable = false, length = 50)
    private String aggregateType;

    @Column(name = "aggregate_id", nullable = false, length = 100)
    private String aggregateId;

    @Column(name = "correlation_id", nullable = false)
    private UUID correlationId;

    @Column(name = "causation_id")
    private UUID causationId;

    @Column(name = "schema_version", nullable = false)
    private int schemaVersion;

    @Column(name = "payload", nullable = false, columnDefinition = "text")
    private String payload;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "status", nullable = false, length = 16)
    private String status;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected OutboxEventEntity() {
        // required by JPA
    }

    static OutboxEventEntity pending(
            UUID eventId,
            String eventType,
            String aggregateType,
            String aggregateId,
            UUID correlationId,
            UUID causationId,
            int schemaVersion,
            String payload,
            Instant occurredAt) {
        OutboxEventEntity e = new OutboxEventEntity();
        e.eventId = eventId;
        e.eventType = eventType;
        e.aggregateType = aggregateType;
        e.aggregateId = aggregateId;
        e.correlationId = correlationId;
        e.causationId = causationId;
        e.schemaVersion = schemaVersion;
        e.payload = payload;
        e.occurredAt = occurredAt;
        e.status = "PENDING";
        return e;
    }

    void markSent(Instant sentAt) {
        this.status = "SENT";
        this.sentAt = sentAt;
    }

    UUID getEventId() {
        return eventId;
    }

    String getEventType() {
        return eventType;
    }

    String getAggregateType() {
        return aggregateType;
    }

    String getAggregateId() {
        return aggregateId;
    }

    UUID getCorrelationId() {
        return correlationId;
    }

    UUID getCausationId() {
        return causationId;
    }

    int getSchemaVersion() {
        return schemaVersion;
    }

    String getPayload() {
        return payload;
    }

    Instant getOccurredAt() {
        return occurredAt;
    }

    String getStatus() {
        return status;
    }
}
