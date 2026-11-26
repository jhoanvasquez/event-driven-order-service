# Domain glossary (ubiquitous language)

Class and method names must match the terms here. If the language changes, change the names.

## Aggregates & entities

- **Order** — aggregate root. Owns its order lines and enforces its invariants (non-empty lines,
  positive quantities, valid state transitions). Referenced by `OrderId`.
- **OrderLine** — entity inside the `Order` aggregate: a `Sku` and a `Quantity`.
- **Payment** — aggregate in the Payments context: the state of capturing money for an order.

## Value objects

- **OrderId** — identity of an order (UUID-backed).
- **Money** — amount + currency; non-negative; scaled to the currency's fraction digits.
- **Sku** — stock-keeping unit; a validated product code.
- **Quantity** — a positive integer count of a line item.
- **CorrelationId** — ties a REST request to every event and log line it causes.

## Order lifecycle

`PLACED → PAYMENT_PENDING → PAID → CONFIRMED`, with `PAYMENT_FAILED` and `CANCELLED` as terminal
branches. Illegal transitions are rejected by the aggregate.

## Events

- **OrderPlaced** (domain event) — an order was created; recorded in the outbox in the same
  transaction. Published as the integration event `orders.order-placed.v1`.
- **PaymentCaptured** (domain event) — the gateway captured payment; order moves to `PAID`.
- **PaymentRejected** (domain event) — a business decline; order moves to `PAYMENT_FAILED`.
- **OrderCancelled** (domain event) — order cancelled before payment.

## Payment outcomes (sealed result)

- **Approved** — gateway captured payment (`transactionId`).
- **Declined** — business rejection (e.g. card declined). A normal domain outcome, not retried.
- **RetryableFailure** — a transient fault (timeout, 5xx, reset). Retried, then tiered, then DLQ.

## Infrastructure concepts (not domain, but shared language)

- **Outbox** — table holding events committed with the state change; a relay publishes them.
- **Inbox** — table of processed `eventId`s; makes consumers idempotent under at-least-once.
- **DLQ** — dead-letter queue; the parking lot for messages that can't be processed.
- **Integration event** — the versioned public contract on the broker (`orders.order-placed.v1`).
