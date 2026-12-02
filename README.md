# Order & Payment Service

[![CI](https://github.com/jhoanvasquez/event-driven-order-service/actions/workflows/ci.yml/badge.svg)](https://github.com/jhoanvasquez/event-driven-order-service/actions/workflows/ci.yml)

A production-grade, **event-driven** backend in **Java 21** — hexagonal architecture, DDD, and real
failure handling (transactional outbox, retries, a circuit breaker, delayed retry tiers, and a DLQ
with a replay tool).

> A **reference implementation** with a **simulated** payment gateway — not a production system.
> It exists to demonstrate design judgment and failure behaviour, not to process real money.

---

## The problem

Reliable order and payment processing **when dependencies fail**. The easy 80% is the happy path;
the hard 20% is what happens when the payment gateway times out, the broker hiccups, a message is
poison, or the same event is delivered twice. This project is about that 20%: making the failure
behaviour **designed, demonstrable, and tested**, not hoped for.

`POST /orders` creates an `Order` and records an `OrderPlaced` event **in the same DB transaction**.
A relay publishes it to RabbitMQ; the payment consumer calls the gateway behind a timeout + retry +
circuit breaker, then the order moves to `PAID` or `PAYMENT_FAILED`. Anything unprocessable flows
through retry tiers to a DLQ, which an operator can replay.

Order lifecycle: `PLACED → PAYMENT_PENDING → PAID → CONFIRMED`, with `PAYMENT_FAILED` and `CANCELLED`
as terminal branches.

---

## Architecture at a glance

Multi-module Maven build; the compiler enforces `adapters → application → domain`, nothing pointing
outward. ArchUnit catches the finer rules.

```
domain/                   pure Java 21 — aggregates, value objects (records), sealed events
application/              use cases + ports (depends only on domain)
adapters-in-rest/         REST controllers, request/response records, Problem Details, admin replay
adapters-in-messaging/    RabbitMQ consumer, retry tiers, DLQ routing, inbox idempotency
adapters-out-persistence/ JPA, outbox, inbox, replay audit; persistence models + mappers
adapters-out-messaging/   outbox relay (publisher confirms), DLQ replay channel
adapters-out-payment/     gateway client + Resilience4j + anti-corruption layer
bootstrap/                Spring Boot main, wiring, security, config (sees everything)
architecture-tests/       ArchUnit rules
```

C4 context and container diagrams: **[docs/architecture.md](docs/architecture.md)**.

---

## Three key decisions (with trade-offs)

**1. Transactional outbox, not direct publish** — [ADR 0003](docs/adr/0003-transactional-outbox.md)
Publishing an event and committing the state change can't be made atomic (the dual-write problem):
a crash between them loses the event or emits one for a change that rolled back. So the event is
written to an `outbox` table in the same transaction as the order; a relay publishes it afterwards
with publisher confirms. *Trade-off:* eventual consistency (a short publish delay) and at-least-once
delivery — which is why **consumers are idempotent** (an inbox table).

**2. Delay tiers with queue-level TTL, not per-message TTL** — [ADR 0004](docs/adr/0004-message-retry-tiers.md)
Message-level retries use one queue per delay tier (5s / 30s / 5m), each with a queue TTL, that
dead-letter back to the main queue. Per-message TTL would head-of-line block: an expired long-delay
message only leaves at the head of the queue, stalling shorter ones behind it. An **own `x-attempt`
counter** (not `x-death`) lets an open circuit retry *without* burning an attempt. *Trade-off:* more
topology (three tier queues + two exchanges) for non-blocking, fair retries.

**3. Separate persistence model, not records-as-entities** — [ADR 0001](docs/adr/0001-hexagonal-multi-module.md)
JPA entities need a no-arg constructor and mutable fields; that conflicts with records and with an
aggregate protecting its invariants. So the domain stays pure and the persistence adapter maps to
separate `@Entity` classes both ways. *Trade-off:* mapping boilerplate for a domain that never
depends on the framework (and an ArchUnit rule that proves it).

More: [RabbitMQ vs Kafka](docs/adr/0002-rabbitmq-vs-kafka.md) · [virtual threads](docs/adr/0005-virtual-threads.md).

---

## Resilience, in two layers

| Layer | Where | What |
|---|---|---|
| In-process | `adapters-out-payment` | timeout · retry (backoff + jitter) · circuit breaker · error classifier (transient vs permanent) |
| Message-level | `adapters-in-messaging` | delay retry tiers · `x-attempt` counter · permanent → DLQ · **open circuit does not burn attempts** · DLQ replay |

A business decline is **not** a failure — it's a normal `PaymentRejected` outcome, acknowledged.

---

## Evidence

The failure behaviour is proven by tests — ~88 across the modules, including Testcontainers
(Postgres + RabbitMQ) and WireMock integration tests. Each named failure scenario links to the test
that proves it: **[docs/failure-scenarios.md](docs/failure-scenarios.md)**.

| Signal | Status |
|---|---|
| Multi-module build, ArchUnit dependency rules | ✅ 6 rules green |
| Domain free of frameworks, mutation-tested | ✅ PIT **90%** mutation score |
| Transactional outbox + idempotent inbox | ✅ integration-tested |
| Timeout · retry+jitter · circuit breaker | ✅ WireMock resilience tests |
| Retry tiers + attempt counter + DLQ | ✅ poison → DLQ at `x-attempt` max |
| Open circuit does not consume retry attempts | ✅ unit-tested |
| DLQ replay + audit + metrics | ✅ end-to-end (poison → DLQ → replay → PAID) |
| Secured admin/ops surface | ✅ 401 without auth |

---

## Results

Correctness and failure behaviour are tested and green (above). Performance numbers come from the
load test (`load/README.md`), run with and without the `vt` (virtual threads) profile — **measure,
don't assume** ([ADR 0005](docs/adr/0005-virtual-threads.md)).

| Metric | Platform threads | Virtual threads (`vt`) |
|---|---|---|
| Throughput (orders/s) | _run `load/order-load.js`_ | _run with `SPRING_PROFILES_ACTIVE=vt`_ |
| Latency p95 / p99 | _…_ | _…_ |
| Error rate | _…_ | _…_ |
| Outbox backlog under load | _`orders_outbox_pending`_ | _…_ |

> These cells are placeholders on purpose — fill them with your measured numbers.

---

## What went wrong (and what I changed)

While writing the DLQ integration test, the poison message never reached the DLQ. The cause turned
out **not** to be a bug: once enough gateway calls failed, the **circuit breaker opened**, and an
open circuit retries *without burning an attempt* (by design — a down dependency must not push
healthy messages to the DLQ). So the message retried forever instead of being dead-lettered.

That's two resilience features interacting correctly. The fix was in the **test**, not the code:
to exercise the tiers-then-DLQ path (which burns attempts), the test keeps the breaker closed. The
episode is documented in [ADR 0004](docs/adr/0004-message-retry-tiers.md) and
[failure-scenarios.md](docs/failure-scenarios.md) — it's a good example of why failure behaviour has
to be *measured*, not assumed.

---

## Build & run

No local JDK 21 / Maven needed — everything runs in Docker.

```bash
# Full stack: service + Postgres + RabbitMQ + gateway stub (approves payments)
docker compose up -d --build

# Place an order
curl -X POST http://localhost:8080/orders \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: demo-1' \
  -d '{"lines":[{"sku":"SKU-1","quantity":1,"unitPrice":{"amount":10.00,"currency":"USD"}}]}'

# Fetch it (watch it reach PAID)
curl http://localhost:8080/orders/<id>

# Build, test, verify architecture (JDK 21 via Docker)
docker run --rm -v "$PWD":/app -w /app maven:3.9-eclipse-temurin-21 mvn -B verify
```

Walk the full failure story with **[docs/demo.md](docs/demo.md)**.

## API

| Method | Path | Auth | Purpose |
|---|---|---|---|
| `POST` | `/orders` | public | Place an order (requires `Idempotency-Key` header) |
| `GET` | `/orders/{id}` | public | Fetch an order |
| `POST` | `/admin/dlq/replay?max=N` | ADMIN (Basic) | Replay parked DLQ messages |
| `GET` | `/actuator/health/{liveness,readiness}` | public | Probes |
| `GET` | `/actuator/metrics`, `/actuator/prometheus` | ADMIN | Metrics (`orders.outbox.pending`, `orders.dlq.depth`, breaker state) |

Event contract: **[docs/asyncapi.yaml](docs/asyncapi.yaml)**. Operations: **[docs/runbook.md](docs/runbook.md)**.

## Stack

Java 21 · Spring Boot 3.3 (kept out of `domain`) · Maven multi-module · PostgreSQL + Spring Data JPA
+ Flyway · RabbitMQ (quorum queues, DLX, TTL tiers) · Resilience4j · Spring Security · Micrometer +
Prometheus · Testcontainers · ArchUnit · WireMock · PIT · Docker · GitHub Actions (+ Trivy,
Dependabot).

## The production gap

What would change for a real system: OAuth2/JWT on the order API behind a gateway (here only the
admin surface is authenticated); a managed/clustered broker and DB with backups; secrets from a
vault; a real payment gateway with contract tests; horizontal scaling of the relay and consumers;
and the measured load/soak numbers filled into the results table above.
