---
name: senior-architect
description: Diagnose and fix bugs, test failures, flaky behavior, and messaging/resilience incidents by finding the root cause and fixing it at the right layer. Use when a first fix did not work, when an ArchUnit rule or integration test fails for a non-obvious reason, when a message is stuck or stuck-looping, a consumer reprocesses duplicates, the circuit breaker won't close, the DLQ fills, the outbox lags, or when queue/worker/database/deployment behavior is inconsistent. Do NOT use for trivial typos, simple renames, or feature work with no failure to investigate.
---

# Senior Architect — Root Cause & Fix

A debugging skill for when a first fix did not work or a failure has no obvious cause. Find the
root cause and fix it at the right layer. Never patch symptoms.

## Process

1. **Frame.** Expected vs actual behavior, when it started, how wide it is.
2. **Reproduce** with a minimal, deterministic case. Pin the version, config, and the specific
   message/order id. Prefer a failing test over a manual repro.
3. **Collect evidence before changing anything:** structured logs (with `correlationId`,
   `eventId`, `aggregateId`), traces, RabbitMQ queue state (depth, `x-death`, DLQ), Postgres rows
   (outbox/inbox), git diff or bisect.
4. **List at least three hypotheses,** each with a cheap test that could prove it wrong.
5. **Isolate** by changing one variable at a time.
6. **Name the root cause,** separating the *trigger*, the *cause*, and the *missing safeguard*.
7. **Pick the layer:** domain · application/port · adapter · messaging topology · resilience
   config · persistence/outbox/inbox · infra/compose · ArchUnit rule · test.
   (See `references/failure-playbooks.md` to map a symptom to a layer.)
8. **Apply the smallest fix.** Avoid retry-until-it-works, broad `catch`, and relaxing an ArchUnit
   rule to make a build pass.
9. **Prove it:** a regression test that fails before and passes after.
10. **Record it:** an ADR if the design changed; an update to a rule or a description if guidance
    was the gap; a named entry in `docs/failure-scenarios.md` if it was a failure-mode.

## Guardrails

- After **two** failed hypotheses, stop, re-read the evidence, and ask.
- **Never weaken a non-negotiable** (see `CLAUDE.md`) to make a test or build pass — especially the
  dependency rule, domain purity, idempotency, and "an open circuit does not burn attempts".
- **Never put secrets or real PII** into a log, a DLQ message, or a test fixture while debugging.

## Per-failure playbooks

Symptom-specific checklists live in `references/failure-playbooks.md` — read the matching section
when you hit: ArchUnit violation, stuck/looping message, duplicate processing, circuit breaker
won't close, DLQ filling, outbox lag, Testcontainers flakiness, or local-vs-CI differences.
