# Final checklist

The plan's acceptance checklist, against what the repository delivers.

- [x] Multi-module build with ArchUnit rules passing in CI
- [x] Domain module free of framework dependencies, with mutation testing (PIT ~90%)
- [x] Records for value objects, commands, events, and DTOs; sealed events and results
- [x] Transactional outbox and idempotent consumers (inbox)
- [x] Versioned integration events, with an AsyncAPI event catalog (`docs/asyncapi.yaml`)
- [x] Timeouts, retry with backoff + jitter, and circuit breaker on the gateway adapter
- [x] Retry tiers with queue-level TTL, attempt counter, and a DLQ
- [x] Open circuit does not consume retry attempts
- [x] DLQ replay tool, alerts/metrics, and runbook (`docs/runbook.md`)
- [x] Failure scenarios documented and each covered by a test (`docs/failure-scenarios.md`)
- [x] Metrics and health probes (`orders.outbox.pending`, `orders.dlq.depth`, breaker state; liveness/readiness)
- [x] ADRs for key decisions (hexagonal, broker, outbox, retry design, virtual threads)
- [x] README telling the story: problem → decisions → results
- [x] C4 diagrams (context + container) — `docs/architecture.md`
- [x] Dockerfile + `docker compose up` starts the service and all dependencies
- [x] Security on the admin/ops surface; graceful shutdown; CI dependency/image scan
- [ ] **Load/soak numbers measured** — load test is ready (`load/`); run it and fill the README results table
- [ ] **Virtual threads evaluated with measurements** — `vt` profile + ADR 0005; run the comparison
- [ ] **2–3 minute demo video** — script in `docs/demo.md`; record it
- [ ] **CV / LinkedIn / pinned repos updated** — your call, once the numbers are in

The unchecked items need a running load test (your measured numbers) or are outside the codebase
(a recorded video, profile updates). Everything buildable and testable is done and green.

## Traces / distributed tracing

Correlation is carried end to end as `correlationId` (REST → outbox → message headers → consumer).
Full OpenTelemetry span export (Tempo/Jaeger) is wired via Micrometer Tracing when a tracer backend
is added — a small configuration step, not a code change.
