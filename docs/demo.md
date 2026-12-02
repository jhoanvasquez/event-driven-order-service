# Demo — the failure story

A scripted walk-through of the resilience behaviour, end to end. Takes ~5 minutes. Pairs with a
2–3 minute screen recording for the portfolio.

## Setup

```bash
docker compose up -d                 # Postgres + RabbitMQ
# Run the service pointed at a payment-gateway stub (WireMock). For the demo, a stub whose
# behaviour you can toggle (approve / 503 / decline) stands in for the real gateway.
```

Open the RabbitMQ management UI at http://localhost:15672 (guest/guest) and the metrics at
`/actuator/prometheus`.

## 1. Happy path

Stub the gateway to **approve**. Place an order:

```bash
curl -X POST http://localhost:8080/orders \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: demo-1' \
  -d '{"lines":[{"sku":"SKU-1","quantity":1,"unitPrice":{"amount":10.00,"currency":"USD"}}]}'
```

`GET /orders/{id}` → `PLACED`, then shortly `PAID`. Point out the flow: REST → outbox (one DB
transaction) → relay (publisher confirms) → RabbitMQ → consumer → gateway → `PAID`.

## 2. Transient failure recovered by retry

Stub the gateway to return **503 once, then 200**. Place an order. It still reaches `PAID`: the
in-process retry (backoff + jitter) rode out the blip. Nothing hit the DLQ.

## 3. Circuit breaker opens and recovers

Stub the gateway to **always 503**. Place a few orders. Watch
`resilience4j_circuitbreaker_state{name="paymentGateway"}` flip to `open`; calls now short-circuit
(the gateway stub stops receiving requests). Messages retry **without burning attempts** — they are
waiting, not filling the DLQ. Restore the gateway to **approve**: the breaker half-opens, then
closes, and the waiting orders complete.

## 4. Poison message → DLQ

Keep the gateway on **always 503** and let a message exhaust its retry tiers. It lands in
`payment.requested.dlq`. Open it in the management UI: `x-attempt` is at its max, with
`x-failure-reason` and `x-failed-at`. `orders_dlq_depth` is now `> 0` — the alert condition.

## 5. Replay

Fix the gateway (**approve**), then replay the DLQ:

```bash
curl -X POST "http://localhost:8080/admin/dlq/replay?max=100"   # -> {"replayed": N}
```

The parked order re-enters the flow and reaches `PAID`. `orders_dlq_depth` returns to zero, and the
replay is recorded in `dlq_replay_audit`. Replaying is safe to repeat — the inbox makes consumers
idempotent.

## The point

Each step maps to a named row in `docs/failure-scenarios.md` and a test that proves it. The system
does not just work on the happy path — its failure behaviour is designed, demonstrable, and covered.
