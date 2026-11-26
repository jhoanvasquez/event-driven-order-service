# ADR 0002 — RabbitMQ as the broker (vs Kafka)

- Status: Accepted
- Date: 2026-11-26

## Context

The design needs: delayed retry tiers, a dead-letter path, per-aggregate routing, and durable
delivery — all demonstrable on demand. The two obvious candidates are RabbitMQ and Kafka.

## Decision

Use **RabbitMQ** (via Spring AMQP, quorum queues).

Why it maps directly to the requirements:

- **Dead-letter exchanges** give a first-class DLQ / parking-lot.
- **Per-queue TTL + DLX** implements delayed retry tiers (5s / 30s / 5m) cleanly, without
  per-message TTL head-of-line blocking.
- **Quorum queues** provide durability and a `delivery-limit` backstop against infinite redelivery.
- **Routing keys / topic exchange** give per-aggregate routing without a partitioning model.
- Ties into existing team experience with ActiveMQ-style brokers.

## Alternatives

**Kafka** would be the better choice when the dominant needs are: long **event retention** and
**replay** from an offset, **very high throughput**, or **stream processing** (Kafka Streams).
Its consumer-group/partition model also gives strong per-key ordering. For this service — modest
throughput, a demonstrable retry/DLQ story, no replay-from-log requirement — Kafka's delayed-retry
and DLQ patterns are more work to build than RabbitMQ's native primitives.

## Consequences

- Positive: retry tiers and DLQ are native and testable with Testcontainers; smaller operational
  surface for a reference implementation.
- Negative: no built-in log retention/replay; replay is handled by our own DLQ replay tool instead.

## When we'd change our mind

If the system grew to need event replay, high-throughput ingestion, long retention, or stream
processing, revisit with a migration ADR to Kafka.
