package com.hardcore.orders.adapters.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * JPA persistence model for an order. Deliberately separate from the {@code Order} aggregate: JPA
 * needs a no-arg constructor and mutable fields, which conflict with the aggregate's invariants and
 * records. The mapper converts both ways.
 *
 * <p>{@code version} is a nullable {@link Long} on purpose: with application-assigned ids, Spring
 * Data uses a null version to recognise a new entity and issue an INSERT rather than a merge.
 */
@Entity
@Table(name = "orders")
class OrderEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "correlation_id", nullable = false)
    private UUID correlationId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 200)
    private String idempotencyKey;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_lines", joinColumns = @JoinColumn(name = "order_id"))
    private List<OrderLineData> lines = new ArrayList<>();

    protected OrderEntity() {
        // required by JPA
    }

    UUID getId() {
        return id;
    }

    void setId(UUID id) {
        this.id = id;
    }

    String getStatus() {
        return status;
    }

    void setStatus(String status) {
        this.status = status;
    }

    UUID getCorrelationId() {
        return correlationId;
    }

    void setCorrelationId(UUID correlationId) {
        this.correlationId = correlationId;
    }

    String getIdempotencyKey() {
        return idempotencyKey;
    }

    void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    List<OrderLineData> getLines() {
        return lines;
    }

    void setLines(List<OrderLineData> lines) {
        this.lines = lines;
    }
}
