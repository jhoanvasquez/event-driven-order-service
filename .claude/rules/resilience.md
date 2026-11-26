# Resilience rules

Paths: `adapters-out-payment/**`, `adapters-in-messaging/**`

Resilience happens in **two layers**. Keep them separate.

## Layer 1 — in-process, around the external call

Applied by a **decorator** on the `PaymentGateway` port (never inside the use case):

1. **Timeout** on every call (connect and read). No unbounded waits.
2. **Retry** for short transient errors: a few attempts, exponential backoff **with jitter**.
3. **Circuit breaker** to stop hammering a failing dependency.
4. **Bulkhead** (optional) to cap concurrent calls.

Decorator order matters. Resilience4j default is `Retry(CircuitBreaker(...))`, so each retry is
counted by the breaker. Verify the order for your version and test it.

**Classify errors** (Strategy pattern):

- **Transient** (timeouts, 502/503/504, connection reset) → retry.
- **Permanent / business** (400, validation, card declined) → do not retry; it is a normal domain
  outcome (`Declined`) or goes straight to the DLQ if the message is malformed.
- **Circuit open** (`CallNotPermittedException`) → do **not** count as a failed attempt and do not
  retry in-process.

## Layer 2 — message-level retry tiers and DLQ

When in-process retries are exhausted, retry at the message level with delayed queues, then a DLQ.

- **One queue per delay tier** (5s, 30s, 5m), each with a **queue-level TTL**. Not per-message TTL.
- **Attempt counter** in a header (`x-attempt`, or derive from `x-death`). After max attempts →
  publish to the DLQ. **Permanent errors skip the tiers** and go straight to the DLQ.
- **When the circuit is open, do not burn attempts.** Pause the listener until the breaker
  half-opens, or route to a delay tier **without incrementing** the counter. A dependency being
  down must not push healthy messages into the DLQ.
- **DLQ message contents:** original payload + headers, error class/message, truncated stack
  trace, attempt count, first/last failure timestamps, original routing key, `correlationId`.
  **Never** secrets or full PII.

## Operating the DLQ

- Alert on DLQ depth > 0 and on the age of the oldest message.
- A **replay tool** (admin endpoint or CLI) moves messages back to the main exchange (all / by id /
  by error type), resets the attempt counter, and writes an audit log. Idempotent consumers make
  replay safe.
- Keep a **runbook** (`docs/runbook.md`): how to read a DLQ message, common causes, how to replay,
  when to discard.

## Testing

- Fault injection on the gateway stub (WireMock): latency, 5xx, malformed body.
- Named end-to-end scenarios, each linked to its test in `docs/failure-scenarios.md`:
  happy path; transient failure then success; breaker opens and recovers; poison message → DLQ;
  DLQ replay; duplicate delivery ignored.
