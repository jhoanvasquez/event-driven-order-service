# ADR 0003 — Transactional outbox, and where domain→integration mapping happens

- Status: Accepted
- Date: 2026-11-30

## Context

The service changes state (places an order) and must publish an event about it. Doing both as two
independent actions is the **dual-write problem**: the DB commit and the broker publish can't be
made atomic, so a crash between them either loses the event or publishes one for a change that
rolled back.

Separately, the event we publish is a **public contract**. Consumers must not break when we
refactor the domain, so the wire format must be decoupled from domain types.

## Decision

**Transactional outbox.** When the order is saved, its integration events are written to an
`outbox_events` table **in the same database transaction**. A scheduled **relay** polls pending
rows, publishes them to RabbitMQ with **publisher confirms**, and only then marks them `SENT`. If a
confirm never arrives the row stays pending and is retried — at-least-once publication.

**Map domain→integration at the application boundary, store the ready envelope.** The use case
pulls the aggregate's domain events and maps them to `IntegrationEvent` envelopes (versioned
`eventType`, stable payload records) via `IntegrationEventMapper`. The outbox stores that envelope;
the relay publishes it verbatim without re-deriving anything.

This differs from "map inside the outbound messaging adapter". We chose the application boundary
because:
- The outbox write must share the order's transaction (a persistence concern), so the envelope has
  to exist at that point anyway.
- Mapping once, at the source, keeps the stored record and the wire message identical and avoids a
  second mapping in the relay.
- Decoupling is still enforced: the mapper builds explicit payload records, never serialises domain
  objects, so a domain refactor cannot leak onto the wire.

## Consequences

- Positive: no lost events, no dual write; the wire contract is explicit and versioned; the relay is
  trivial (ship bytes, confirm, mark sent).
- Negative: events are published after a short polling delay (eventual consistency); a crash can
  publish an event twice, so **consumers must be idempotent** (the inbox — see the consumer).
- The payload shape is an exhaustive `switch` over the sealed `OrderEvent`, so adding a domain event
  forces a conscious wire-contract decision at compile time.

## When we'd change our mind

If sub-second publication mattered, add a post-commit trigger (e.g. `NOTIFY`/CDC) to wake the relay
instead of polling. If the mapping grew complex or consumer-specific, move it into a dedicated
outbound adapter and store domain events in the outbox instead.
