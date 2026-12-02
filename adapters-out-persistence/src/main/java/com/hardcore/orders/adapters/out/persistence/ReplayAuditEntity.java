package com.hardcore.orders.adapters.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Append-only record of a DLQ replay. */
@Entity
@Table(name = "dlq_replay_audit")
class ReplayAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "event_id", nullable = false, length = 100)
    private String eventId;

    @Column(name = "replayed_at", nullable = false)
    private Instant replayedAt;

    protected ReplayAuditEntity() {
        // required by JPA
    }

    ReplayAuditEntity(String eventId, Instant replayedAt) {
        this.eventId = eventId;
        this.replayedAt = replayedAt;
    }
}
