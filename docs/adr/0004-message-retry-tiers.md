# ADR 0004 — Message-level retry tiers, attempt counter, and the open-circuit rule

- Status: Accepted
- Date: 2026-12-02

## Context

In-process resilience (timeout, retry, circuit breaker) handles short blips around a single gateway
call (ADR on the gateway adapter). When those are exhausted the failure is still transient at the
message level and must be retried later — without blocking the consumer, without hammering a failing
dependency, and without losing the message.

## Decision

**Non-blocking delayed retry tiers.** On a transient failure the consumer republishes the message to
a delay-tier queue (`payment.retry.{i}.q`) with a **queue-level TTL**. On TTL expiry the message
dead-letters through a fanout requeue exchange back to the main queue. One queue per tier (default
5s / 30s / 5m); the number of tiers is the maximum number of retries.

Not per-message TTL: expired messages only leave a queue from its head, so a long-delay message
would block shorter ones behind it.

**Our own attempt counter.** An `x-attempt` header, incremented by the consumer — not derived from
`x-death`. This is what lets an open circuit retry **without** counting an attempt: a dependency
being down must not push an otherwise healthy message to the DLQ. `x-death` counts every death,
including those reroutes, so it is the wrong counter for this rule.

**Routing decisions** (in `RetryRouter`):
- transient failure → next tier, `x-attempt + 1`; past the last tier → DLQ;
- dependency unavailable (circuit open, surfaced as `PaymentGatewayUnavailableException`) → first
  tier, `x-attempt` unchanged;
- permanent / unexpected failure → straight to the DLQ.

The consumer catches the outcome and routes, then returns so the container acks the original; the
failed copy now lives in a tier or the DLQ. The main queue also dead-letters to the DLX as a safety
net for hard, unexpected failures. A business decline is **not** a failure — it is a normal
`PaymentRejected` outcome and is acknowledged.

## Consequences

- Positive: retries are non-blocking and spaced out; a flapping dependency cannot starve the DLQ with
  healthy messages; the DLQ only holds genuinely stuck messages, each carrying its attempt count and
  failure context.
- Negative: more topology (three tier queues + two exchanges); retries are delayed by the tier TTLs;
  reasoning about the flow requires the diagram in `RabbitTopology`.
- Replaces the earlier in-memory listener retry + `RepublishMessageRecoverer`, which blocked the
  consumer thread and could not implement the open-circuit rule.

## When we'd change our mind

For very high retry volumes, a single native delayed-message plugin (or a scheduler-driven requeue)
would avoid a queue per tier. If strict per-attempt backoff precision mattered, move scheduling out
of the broker.
