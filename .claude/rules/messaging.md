# Messaging rules

Paths: `adapters-in-messaging/**`, `adapters-out-messaging/**`

Events are a public contract and delivery is at-least-once. Design for duplicates, restarts,
and out-of-order arrival.

## Event types — keep them distinct

- **Domain events** (`OrderPlaced`): internal facts, live in `domain`, no framework types.
- **Integration events** (`orders.order-placed.v1`): the versioned public contract published to
  the broker. Mapped from domain events **in the outbound adapter**, so internal refactors never
  break consumers.

## Envelope

Every message carries: `eventId`, `eventType`, `occurredAt`, `aggregateId`, `correlationId`,
`causationId`, `schemaVersion`, and the payload.

## Delivery and idempotency

- **Transactional outbox.** State change + event commit atomically; the relay publishes afterward
  with **publisher confirms** and marks rows sent. It tolerates restarts and duplicate publication.
- **Inbox table.** Unique `eventId`; the handler inserts and processes in the same transaction.
  Duplicates are ignored, not reprocessed.
- **Manual acknowledgments** only after the transaction commits.
- **No global ordering.** If per-aggregate order is needed, route by `aggregateId` and make
  handlers tolerate out-of-order delivery with version checks.

## Topology (RabbitMQ)

- Declare exchanges, queues, bindings, TTLs, and DLX arguments **as code** in one place, covered
  by an integration test.
- **Quorum queues** for durability; set `delivery-limit` as a backstop against infinite redelivery.
- Retry tiers use **queue-level TTL**, never per-message TTL (a long-delay message would block
  shorter ones at the head of the queue). See `resilience.md` for the tier/DLQ design.

## Schema evolution

- Version events (`v1`, `v2`); add fields backward-compatibly.
- Publish the event catalog (AsyncAPI) under `docs/`.

## Testing

- Integration tests against real RabbitMQ via Testcontainers: topology, publish, consume,
  duplicate-delivery-ignored.
