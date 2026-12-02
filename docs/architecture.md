# Architecture

Hexagonal (ports & adapters), DDD, event-driven. The dependency rule — `adapters → application →
domain`, nothing pointing outward — is enforced by the multi-module build and by ArchUnit.

## C4 — Level 1: System context

```mermaid
flowchart LR
    client["Client / upstream service<br/><i>places and queries orders</i>"]
    operator["Operator<br/><i>replays the DLQ, reads metrics</i>"]
    svc["<b>Order &amp; Payment Service</b><br/>Java 21 · Spring Boot<br/>places orders, captures payment,<br/>handles failures"]
    gateway["Payment Gateway<br/><i>external, simulated</i>"]

    client -->|"REST (JSON)"| svc
    operator -->|"REST admin (Basic auth)"| svc
    svc -->|"authorize payment<br/>(timeout, retry, breaker)"| gateway
```

## C4 — Level 2: Containers

```mermaid
flowchart TB
    client["Client"]
    operator["Operator"]

    subgraph service [Order & Payment Service]
      rest["<b>REST adapter</b><br/>controllers, Problem Details,<br/>idempotency key, admin replay"]
      core["<b>Application + Domain</b><br/>use cases, ports,<br/>Order aggregate (pure Java 21)"]
      relay["<b>Outbox relay</b><br/>@Scheduled, publisher confirms"]
      consumer["<b>Payment consumer</b><br/>inbox idempotency,<br/>retry tiers, DLQ routing"]
      paymentAdapter["<b>Payment adapter (ACL)</b><br/>HTTP client + Resilience4j"]
    end

    db[("<b>PostgreSQL</b><br/>orders · outbox · inbox<br/>replay audit")]
    broker["<b>RabbitMQ</b><br/>orders.exchange<br/>retry tiers · DLQ"]
    gateway["Payment Gateway<br/><i>external, simulated</i>"]

    client -->|"POST /orders, GET /orders/{id}"| rest
    operator -->|"POST /admin/dlq/replay"| rest
    rest --> core
    core -->|"save order + event<br/>(one transaction)"| db
    relay -->|"read PENDING"| db
    relay -->|"publish integration event"| broker
    broker -->|"OrderPlaced"| consumer
    consumer --> core
    consumer -->|"record inbox, update order"| db
    core -.->|"via ACL"| paymentAdapter
    paymentAdapter -->|"authorize"| gateway
    consumer -->|"retry tiers / DLQ"| broker
```

## The dependency rule

```
adapters  →  application  →  domain
  (REST, messaging,   (use cases     (aggregates,
   persistence,        + ports)       value objects,
   payment)                           sealed events)
```

- `domain` has **zero** framework dependencies (no Spring, JPA, Jackson) — enforced by ArchUnit.
- `application` depends only on `domain`; adapters never depend on each other.
- `bootstrap` is the only module that wires everything (the composition root).

See `docs/adr/` for the decisions behind this structure and the event-driven / resilience design.

## Event flow (the happy path)

```
POST /orders → Order + OrderPlaced in one DB transaction (outbox)
            → relay publishes to RabbitMQ (publisher confirms)
            → payment consumer (inbox dedupe) → gateway authorize
            → PaymentCaptured → order PAID
```

Failure flow: transient gateway errors are retried in-process (backoff + jitter) and, if still
failing, through broker-level delay tiers; an open circuit retries without burning attempts;
exhausted or permanent failures land in the DLQ, which an operator replays once the cause is fixed.
See `docs/failure-scenarios.md`.
