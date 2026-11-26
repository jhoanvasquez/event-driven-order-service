# Order & Payment Service

A production-grade, **event-driven** backend in **Java 21** using **hexagonal architecture** and
**DDD**: records and design patterns used on purpose, a message broker, and real failure handling
(retries, a circuit breaker, and a DLQ).

> A reference implementation with a **simulated** payment gateway — not a production system.

## The problem

Reliable order and payment processing **when dependencies fail**. `POST /orders` creates an
`Order` and an `OrderPlaced` event in one DB transaction (outbox). A relay publishes it to
RabbitMQ; the payment consumer calls an external gateway behind a timeout + retry + circuit
breaker, then emits `PaymentCaptured` or `PaymentRejected`. Anything unprocessable flows through
retry tiers to a DLQ, with a replay tool to recover it.

Order lifecycle: `PLACED → PAYMENT_PENDING → PAID → CONFIRMED`, with `PAYMENT_FAILED` and
`CANCELLED` as terminal branches.

## Architecture at a glance

Multi-module Maven build; the compiler enforces `adapters → application → domain`:

```
domain/                   pure Java 21 — aggregates, value objects (records), sealed events
application/              use cases + ports (depends only on domain)
adapters-in-rest/         REST controllers, request/response records, Problem Details
adapters-in-messaging/    RabbitMQ listeners, retry/DLQ topology, inbox idempotency
adapters-out-persistence/ JPA/JDBC, outbox, inbox; persistence models + mappers
adapters-out-messaging/   outbox relay + publisher (publisher confirms)
adapters-out-payment/     gateway client + resilience decorators + anti-corruption layer
bootstrap/                Spring Boot main, wiring, config (sees everything)
architecture-tests/       ArchUnit rules
```

See `docs/adr/` for the decisions (hexagonal + multi-module, RabbitMQ vs Kafka),
`docs/domain-glossary.md` for the ubiquitous language, and `docs/context-map.md` for the contexts.

## Build & run

This machine has no local JDK 21 / Maven — **build inside Docker** (the CI uses JDK 21 too):

```bash
# Local dependencies
docker compose up -d                 # Postgres + RabbitMQ

# Build, test, verify architecture (JDK 21 via Docker)
docker run --rm -v "$PWD":/app -w /app maven:3.9-eclipse-temurin-21 mvn -B verify
```

With a local JDK 21 and the Maven Wrapper:

```bash
./mvnw verify                        # compile + unit tests + ArchUnit + integration tests
```

## Status

**Week 1 — Foundations.** Multi-module skeleton, Docker Compose, CI (GitHub Actions), ArchUnit
rules enforcing the dependency rule from day one, ADR 0001/0002, and the agent guidance
(`CLAUDE.md`, `.claude/rules/`). The 8-week build-out proceeds one vertical slice at a time.

## The plan

The full engineering plan (domain model, event-driven core, resilience design, testing strategy,
observability, timeline) is tracked separately. Non-negotiables live in `CLAUDE.md`.
