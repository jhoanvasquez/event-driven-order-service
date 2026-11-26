# Failure playbooks

Symptom → likely layer → checklist. Read the matching section. Confirm with evidence before
changing anything.

## ArchUnit rule violation

- Read the exact rule and the reported class. The rule is right until proven otherwise.
- Trigger: a class imports across a forbidden boundary (adapter→adapter, application→adapter,
  domain→framework).
- Fix at the design layer: introduce/depend on a **port** instead of a concrete class; move the
  offending type to the correct module. Do **not** relax the rule.

## Stuck or looping message

- Evidence: queue depth, the message `x-death` header, `x-attempt`, DLQ depth.
- Causes: missing/incorrect binding; TTL not firing because it's per-message not per-queue; no
  `delivery-limit` so redelivery loops; permanent error not classified as permanent.
- Fix: topology as code + the error classifier; permanent errors skip tiers → DLQ.

## Duplicate processing

- Evidence: same `eventId` processed twice; inbox row missing or inserted outside the handler tx.
- Cause: inbox insert and processing not in the same transaction; ack before commit.
- Fix: insert-and-process in one transaction; manual ack after commit; assert with a
  duplicate-delivery test.

## Circuit breaker won't close

- Evidence: breaker state metric stuck OPEN; `CallNotPermittedException` counted as failures.
- Causes: `CallNotPermittedException` not in `ignoreExceptions`; half-open permitted calls still
  failing; retry wrapping the breaker so retries inflate the failure window.
- Fix: ignore circuit-open in retry; verify decorator order; tune half-open config; test with the
  WireMock stub toggling 5xx then recovery.

## DLQ filling

- Evidence: DLQ depth > 0 and climbing; oldest-message age rising.
- Causes: a dependency down and the open circuit **is** burning attempts (healthy messages land in
  DLQ); poison message not classified permanent; attempt limit too low.
- Fix: open circuit must not increment the attempt counter (pause listener or route without
  increment); classify permanent vs transient; use the replay tool after recovery.

## Outbox lag

- Evidence: outbox backlog metric high; relay publish latency up; rows not marked sent.
- Causes: relay not running, publisher confirms not awaited, broker unavailable, batch too small.
- Fix: confirm relay liveness; await publisher confirms before marking sent; backpressure/tuning.

## Testcontainers flakiness

- Evidence: passes locally, fails in CI, or vice versa; timeouts on container start.
- Causes: port assumptions, missing health wait, shared state between tests, image pull limits.
- Fix: wait on container health; unique resources per test; no fixed host ports in tests.

## Local-vs-CI differences

- Evidence: green locally, red in CI (or the reverse).
- Causes: JDK version drift (local JDK 8 vs CI JDK 21 — always build via the Docker JDK 21 image
  locally), timezone/locale, env vars, Docker availability.
- Fix: reproduce in the same `maven:3.9-eclipse-temurin-21` image the CI uses.
