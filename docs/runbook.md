# Runbook — Order & Payment Service

Operational guide for the on-call engineer. Reference implementation; adapt thresholds for real use.

## Signals to watch

| Metric (`/actuator/prometheus`) | Meaning | Alert when |
|---|---|---|
| `orders_dlq_depth` | Messages parked in the DLQ | `> 0` (warning), rising (page) |
| `orders_outbox_pending` | Events awaiting publication (relay backlog) | Sustained `> 0` for minutes |
| `resilience4j_circuitbreaker_state{name="paymentGateway"}` | Gateway breaker state | `open` for more than a few minutes |
| `resilience4j_circuitbreaker_failure_rate` | Gateway failure rate | High and climbing |

## The DLQ is not empty

1. **Look, don't act.** Inspect a parked message (RabbitMQ management UI, queue `payment.requested.dlq`).
   Headers carry the story: `eventId`, `eventType`, `aggregateId`, `x-attempt` (how many tiers it
   walked), `x-failure-reason`, `x-failed-at`. The body is the event payload. **No secrets or PII** are
   in there by design.
2. **Classify the cause.**
   - *Dependency was down* (gateway 5xx, timeouts): usually safe to replay once it is healthy again.
   - *Poison/malformed message* (deserialization, unexpected state): do **not** replay blindly — fix
     the code or the data first, or discard the message.
3. **Confirm the dependency is healthy** before replaying (breaker closed, gateway returning 200s).
4. **Replay:**
   ```bash
   curl -X POST "http://<host>/admin/dlq/replay?max=100"
   # -> {"replayed": N}
   ```
   Replay resets the attempt counter and re-publishes to the main exchange. Every replay is recorded
   in `dlq_replay_audit` (append-only: `event_id`, `replayed_at`). Consumers are idempotent (the
   inbox), so replaying an already-processed event is a no-op.
5. **Verify** the orders progress (`GET /orders/{id}` → `PAID`/`PAYMENT_FAILED`) and that
   `orders_dlq_depth` returns to zero.

## The outbox backlog is growing

- Check the relay is running and the broker is reachable. The relay publishes with publisher confirms
  and only marks rows `SENT` on confirm, so a backlog means it cannot publish (broker down, confirms
  not arriving). Fix the broker; the relay drains on the next tick. No events are lost (outbox is
  durable).

## The breaker is stuck open

- The gateway is failing or slow. Messages are retrying without burning attempts, so they are **not**
  piling into the DLQ — they wait. Fix/restore the gateway; the breaker half-opens automatically and
  closes once calls succeed. If it must be forced, restart is the blunt option; prefer fixing the
  dependency.

## When to discard a DLQ message

- It is genuinely unprocessable (bad data, a bug that will reject it forever) and replaying only loops
  it back. Record why, then purge it from the DLQ. Prefer a code/data fix and a regression test
  (add a row to `failure-scenarios.md`).
