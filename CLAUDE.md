# CLAUDE.md — Order & Payment Service

Guidance for Claude Code in this repo. Loaded at the start of every session. Keep it short.

## Project

Event-driven **Order & Payment** backend: `POST /orders` creates an `Order` aggregate and
records an `OrderPlaced` event in the same DB transaction (outbox). A relay publishes it to
RabbitMQ; the payment consumer calls an external gateway (timeout + retry + circuit breaker),
then emits `PaymentCaptured` or `PaymentRejected`. Anything unprocessable flows through retry
tiers to a DLQ. A reference implementation with a simulated gateway — not a production system.

**Current phase:** All 8 planned weeks delivered (domain, REST + persistence, event-driven
outbox/inbox, payment resilience with retry tiers + DLQ, DLQ replay + metrics, hardening, docs +
C4). Remaining is outside the codebase: run the load test and fill the README results table, and
record the demo video (`docs/demo.md`).

## Non-negotiables

These override convenience. Never weaken one to make a test or build pass.

1. **The dependency rule holds:** `adapters → application → domain`. Nothing points outward.
   Enforced by the module graph **and** ArchUnit. A violation is a bug, not a style nit.
2. **`domain` has zero framework dependencies.** No Spring, no JPA, no Jackson — ever.
3. **Separate persistence models from domain objects.** JPA entities live in the adapter;
   mappers convert both ways. No JPA annotations in `domain`.
4. **Consumers are idempotent.** At-least-once delivery → every event has an `eventId`;
   the inbox records processed ids and duplicates are ignored.
5. **Transactional outbox.** State change and event commit atomically; the relay publishes
   afterwards. No dual writes.
6. **No unbounded retries and no infinite waits.** Every external call has a timeout; retries
   use backoff + jitter and a hard attempt limit; an open circuit does **not** burn attempts.
7. **Every change ships with a test.** Bug fixes ship with a regression test.
8. **No new framework or datastore without an ADR** in `docs/adr/`.
9. **No secrets in the repo.** Config via env vars; keep `env.example` with placeholders only.
10. **An ADR for every non-obvious decision.** Written judgment is part of the deliverable.

## Stack

Java 21 (LTS) · Spring Boot 3.3 (kept out of `domain`) · Maven multi-module + Wrapper ·
Spring MVC + Bean Validation (RFC 9457 Problem Details) · PostgreSQL + Spring Data JPA + Flyway ·
RabbitMQ via Spring AMQP (quorum queues, DLX, TTL tiers) · Resilience4j · Testcontainers ·
ArchUnit · WireMock · Micrometer + OpenTelemetry + Prometheus · Docker Compose · GitHub Actions.

## Commands

> No local JDK 21 / Maven on this machine. Build inside Docker (the CI uses JDK 21 too).

```bash
# Local deps
docker compose up -d                 # Postgres + RabbitMQ

# Build / test / verify architecture (JDK 21 via Docker)
docker run --rm -v "$PWD":/app -w /app maven:3.9-eclipse-temurin-21 mvn -B verify

# Once a JDK 21 + the wrapper are available locally:
./mvnw verify                        # compile + unit tests + ArchUnit + integration tests
./mvnw -pl architecture-tests test   # just the architecture rules
```

## Repo map

```
order-service/
├── domain/                   pure Java 21: aggregates, value objects, sealed domain events
├── application/              use cases + ports (depends only on domain)
├── adapters-in-rest/         REST controllers, request/response records, Problem Details
├── adapters-in-messaging/    RabbitMQ listeners, retry/DLQ topology, inbox idempotency
├── adapters-out-persistence/ JPA/JDBC, outbox, inbox; persistence models + mappers
├── adapters-out-messaging/   outbox relay + publisher (publisher confirms)
├── adapters-out-payment/     gateway client + resilience decorators + anti-corruption layer
├── bootstrap/                Spring Boot main, wiring, config, profiles (sees everything)
├── architecture-tests/       ArchUnit rules
└── docs/                     adr/, domain-glossary.md, context-map.md
```

## How to work

- **Plan first** for any change touching multiple modules. Work in **vertical slices**
  (one slice per PR; split if a change exceeds ~400 lines).
- **Test behavior, not implementation.** Domain tests need no mocks or Spring.
- A change is **done** only when: `verify` passes (tests + ArchUnit), descriptions are complete,
  and any non-obvious decision has an ADR.
- When something breaks — a flaky test, a wrong retry, a message stuck, an open circuit that
  won't close, a DLQ that fills — use the **`senior-architect` skill**
  (`.claude/skills/senior-architect/`). Reproduce, collect evidence (logs, traces, queue state),
  form a hypothesis, fix at the right layer, and ship a regression test.

## Rules

Scoped guidance lives in `.claude/rules/`. Read the one matching the files you touch:
`domain.md`, `messaging.md`, `resilience.md`, `testing.md`, `git-and-prs.md`.
