# ADR 0005 — Virtual threads: evaluate, don't assume

- Status: Accepted (as an experiment behind a profile)
- Date: 2026-12-02

## Context

The service is I/O-bound: REST handlers wait on the DB, the consumer waits on the DB and the
payment gateway. Java 21 virtual threads promise cheap blocking — one thread per request without a
bounded pool. It is tempting to turn them on everywhere. The discipline the plan demands is:
**measure, don't assume.**

## Decision

Make virtual threads a toggle, not a default. The `vt` Spring profile sets
`spring.threads.virtual.enabled=true`, which runs Tomcat and blocking work on virtual threads. We run
the same load test with and without the profile and compare throughput, latency (p95/p99), and
resource use before committing to either.

```
# platform threads (default)
docker compose up
# virtual threads
SPRING_PROFILES_ACTIVE=vt docker compose up
```

## Pitfalls to watch (why "measure")

- **Pinning.** A virtual thread that blocks inside a `synchronized` block pins its carrier thread,
  defeating the point. Our hot paths use `@Transactional` (lock-free) and the JDBC driver; audit any
  `synchronized` around blocking calls. (Jump to thread-per-core only after profiling.)
- **Connection pools become the real limit.** With unbounded virtual threads, the HikariCP pool size
  (and the RabbitMQ consumer concurrency) is the actual concurrency ceiling. Tune
  `spring.datasource.hikari.maximum-pool-size` to the DB's capacity, not to the thread count.
- **Thread-locals.** Per-request thread-locals that assumed a bounded pool can balloon; prefer
  scoped values or explicit context.
- **Observability.** Thread dumps and pool metrics mean something different; watch carrier-thread
  starvation.

## Consequences

- Positive: a one-line, reversible experiment; honest numbers instead of a cargo-culted default.
- Negative: two configurations to test; the result is "it depends on the measured workload", not a
  blanket yes.

## When we'd change our mind

If, under our load profile, virtual threads measurably improve tail latency or throughput at equal
or lower resource cost, make the `vt` profile the default and record the numbers here. If they don't
move the needle, keep platform threads and a tuned pool.
