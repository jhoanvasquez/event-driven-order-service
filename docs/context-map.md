# Context map

One deployable, three bounded contexts separated by packages/modules. Contexts communicate by
**events** (choreography), never by reaching into each other's model.

```
          OrderPlaced (orders.order-placed.v1)
 ┌───────────────┐  ───────────────────────────►  ┌────────────────┐
 │   Ordering    │                                 │   Payments     │
 │  (Order,      │                                 │ (Payment,      │
 │   lifecycle)  │  ◄───────────────────────────   │  gateway ACL)  │
 └───────────────┘   PaymentCaptured / Rejected    └────────────────┘
          │                                                 │
          │ PaymentCaptured                                 │
          ▼                                                 │
 ┌────────────────┐                                         │
 │ Notifications  │  ◄──────────────────────────────────────┘
 │  (optional,    │   second consumer on the same event
 │   thin)        │
 └────────────────┘
```

## Contexts

- **Ordering** — owns the `Order` aggregate, order lines, and the lifecycle. Publishes
  `OrderPlaced`. Reacts to `PaymentCaptured` / `PaymentRejected` to advance the order.
- **Payments** — owns `Payment` and the integration with the external gateway behind an
  **anti-corruption layer**. Consumes `OrderPlaced`, calls the gateway (timeout + retry + circuit
  breaker), and emits `PaymentCaptured` / `PaymentRejected`.
- **Notifications** (optional, thin) — consumes `PaymentCaptured` to demonstrate a second,
  independent consumer on the same event. Cut first if time is short.

## Relationships

- **Ordering → Payments**: choreography via events. No synchronous call, no shared tables.
- **Payments → external Payment Gateway**: anti-corruption layer; gateway types never leak inward.
- **Eventual consistency is explicit**: between `OrderPlaced` and the order reaching `PAID`, a read
  of the order may show `PAYMENT_PENDING`. Document the window where it matters.

## Patterns

Choreography first. Introduce an orchestrator/saga only if the flow grows enough to justify it —
and write an ADR if we do.
